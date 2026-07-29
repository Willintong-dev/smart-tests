package com.yuno.smarttests.clients

import com.fasterxml.jackson.databind.JsonNode
import com.yuno.smarttests.domains.exceptions.PreparationException
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import java.util.UUID

@Component
class StagingCustomerClient(
    @Qualifier("stagingRestClient") private val restClient: RestClient,
) {
    fun createTestCustomer(country: String): String {
        val suffix = UUID.randomUUID().toString().substring(0, 8)
        val body =
            mapOf(
                "merchant_customer_id" to "smart-tests-$suffix",
                "first_name" to "Test",
                "last_name" to "User",
                "email" to "smart-tests+$suffix@y.uno",
                "country" to country,
            )
        val response =
            try {
                restClient
                    .post()
                    .uri("/v1/customers")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode::class.java)
            } catch (exception: RestClientException) {
                throw PreparationException("Staging customer creation failed: ${exception.message}")
            }
        return response?.path("id")?.takeIf { it.isTextual }?.asText()
            ?: throw PreparationException("Staging customer response has no id")
    }
}
