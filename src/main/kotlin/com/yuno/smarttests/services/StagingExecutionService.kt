package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.JsonNode
import com.yuno.smarttests.clients.DatadogLogsClient
import com.yuno.smarttests.clients.StagingPaymentClient
import com.yuno.smarttests.clients.queries.PublicApiPaymentQuery
import com.yuno.smarttests.config.YunoStagingProperties
import com.yuno.smarttests.domains.clients.LogEnvironment
import com.yuno.smarttests.domains.exceptions.SearchException
import org.springframework.stereotype.Service

data class StagingEvidence(
    val request: JsonNode,
    val publicApiResponse: JsonNode,
    val gatewayResponse: JsonNode?,
    val traceId: String?,
)

@Service
class StagingExecutionService(
    private val stagingPaymentClient: StagingPaymentClient,
    private val datadogLogsClient: DatadogLogsClient,
    private val logParser: PublicApiPaymentLogParser,
    private val properties: YunoStagingProperties,
) {
    fun execute(stagingRequest: JsonNode): StagingEvidence {
        val result = stagingPaymentClient.createPayment(stagingRequest)
        val directProviderResponse = providerResponse(result.publicApiResponse)
        val paymentLog =
            if (directProviderResponse == null) {
                result.paymentCode?.let { pollPaymentLog(it) }
            } else {
                null
            }
        return StagingEvidence(
            request = stagingRequest,
            publicApiResponse = result.publicApiResponse,
            gatewayResponse = directProviderResponse ?: paymentLog?.providerResponse(),
            traceId = result.traceId ?: paymentLog?.traceId,
        )
    }

    private fun providerResponse(publicApiResponse: JsonNode): JsonNode? {
        val transactions = publicApiResponse.path("transactions")
        val transaction = if (transactions.isArray) transactions.firstOrNull() else transactions
        return transaction
            ?.path("provider_data")
            ?.takeIf { !it.isMissingNode && !it.isNull }
    }

    private fun pollPaymentLog(paymentCode: String): PublicApiPaymentLog? {
        repeat(properties.evidencePollAttempts) { attempt ->
            val events =
                try {
                    datadogLogsClient.search(LogEnvironment.STAGING, PublicApiPaymentQuery.byPaymentCode(paymentCode), limit = 1)
                } catch (exception: SearchException) {
                    emptyList()
                }
            events.firstOrNull()?.let(logParser::parse)?.let { return it }
            if (attempt < properties.evidencePollAttempts - 1) {
                Thread.sleep(properties.evidencePollDelayMillis)
            }
        }
        return null
    }
}
