package com.yuno.smarttests.clients

import com.fasterxml.jackson.databind.JsonNode
import com.yuno.smarttests.domains.exceptions.ExecutionException
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException
import java.util.UUID

data class StagingPaymentResult(
    val paymentCode: String?,
    val publicApiResponse: JsonNode,
    val traceId: String? = null,
)

@Component
class StagingPaymentClient(
    @Qualifier("stagingRestClient") private val restClient: RestClient,
) {
    fun createPayment(body: JsonNode): StagingPaymentResult {
        val entity =
            try {
                restClient
                    .post()
                    .uri("/v1/payments")
                    .header("X-Idempotency-Key", UUID.randomUUID().toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toEntity(JsonNode::class.java)
            } catch (exception: RestClientResponseException) {
                throw ExecutionException(
                    "Staging payment failed with status ${exception.statusCode.value()}: ${exception.responseBodyAsString}",
                    exception,
                )
            } catch (exception: RestClientException) {
                throw ExecutionException("Staging payment call failed: ${exception.message}", exception)
            }
        val response = entity.body ?: throw ExecutionException("Staging payment returned an empty response")
        return StagingPaymentResult(
            paymentCode =
                response.path("id").takeIf { it.isTextual }?.asText()
                    ?: response.path("code").takeIf { it.isTextual }?.asText(),
            publicApiResponse = response,
            traceId = entity.headers.getFirst("x-trace-id"),
        )
    }
}
