package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.JsonNode
import com.yuno.smarttests.clients.DatadogLogsClient
import com.yuno.smarttests.clients.queries.PublicApiPaymentQuery
import com.yuno.smarttests.domains.MatchQuality
import com.yuno.smarttests.domains.SearchCriteria
import com.yuno.smarttests.domains.clients.LogEnvironment
import org.springframework.stereotype.Service

data class ProductionEvidence(
    val paymentId: String,
    val traceId: String,
    val request: JsonNode,
    val gatewayResponse: JsonNode,
    val matchQuality: MatchQuality,
)

private data class ProductionCandidate(
    val paymentId: String,
    val providerResponse: JsonNode,
    val approved: Boolean,
    val log: PublicApiPaymentLog,
)

@Service
class ReplaySearchService(
    private val datadogLogsClient: DatadogLogsClient,
    private val logParser: PublicApiPaymentLogParser,
) {
    private val approvedStatuses = setOf("SUCCEEDED", "APPROVED")

    fun findProductionPayment(
        criteria: SearchCriteria,
        excludedPaymentIds: Set<String>,
    ): ProductionEvidence? {
        PublicApiPaymentQuery.tieredQueries(criteria).forEach { tieredQuery ->
            val candidate =
                datadogLogsClient
                    .search(LogEnvironment.PROD, tieredQuery.query)
                    .mapNotNull(logParser::parse)
                    .filter { matches(it, criteria, tieredQuery.matchQuality) }
                    .mapNotNull(::toCandidate)
                    .filterNot { it.paymentId in excludedPaymentIds }
                    .sortedWith(compareByDescending<ProductionCandidate> { it.approved }.thenByDescending { it.log.timestamp })
                    .firstOrNull()
            if (candidate != null) {
                return ProductionEvidence(
                    paymentId = candidate.paymentId,
                    traceId = candidate.log.traceId,
                    request = candidate.log.requestBody,
                    gatewayResponse = candidate.providerResponse,
                    matchQuality = tieredQuery.matchQuality,
                )
            }
        }
        return null
    }

    private fun matches(
        log: PublicApiPaymentLog,
        criteria: SearchCriteria,
        matchQuality: MatchQuality,
    ): Boolean {
        val response = log.responseBody
        val methodType = response.path("payment_method").path("type").asText("")
        if (!methodType.equals(criteria.methodType, ignoreCase = true)) return false
        val providerId = response.path("transactions").path("provider_id").asText("")
        if (!providerId.equals(criteria.provider, ignoreCase = true)) return false
        if (matchQuality != MatchQuality.RELAXED_COUNTRY_CURRENCY &&
            !response.path("country").asText("").equals(criteria.country, ignoreCase = true)
        ) {
            return false
        }
        if (matchQuality == MatchQuality.EXACT &&
            !response
                .path("amount")
                .path("currency")
                .asText("")
                .equals(criteria.currency, ignoreCase = true)
        ) {
            return false
        }
        return true
    }

    private fun toCandidate(log: PublicApiPaymentLog): ProductionCandidate? {
        val paymentId =
            log.responseBody
                .path("id")
                .takeIf { it.isTextual }
                ?.asText() ?: return null
        val providerResponse = log.providerResponse() ?: return null
        return ProductionCandidate(
            paymentId = paymentId,
            providerResponse = providerResponse,
            approved = log.responseBody.path("status").asText("") in approvedStatuses,
            log = log,
        )
    }
}
