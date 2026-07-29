package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import com.yuno.smarttests.domains.SearchCriteria
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class PaymentBodySanitizerTest {
    private val objectMapper = ObjectMapper().registerKotlinModule()
    private val sanitizer = PaymentBodySanitizer(objectMapper)
    private val criteria = SearchCriteria(methodType = "CARD", country = "BR", currency = "BRL", provider = "stripe")

    @Test
    fun `keeps only allowlisted non sensitive fields`() {
        val prodRequest =
            objectMapper.readTree(
                """
                {
                  "description": "order 1",
                  "additional_data": {"order": {"items": 2}},
                  "metadata": [{"key": "k", "value": "v"}],
                  "merchant_order_id": "m-1",
                  "payment_method": {"type": "CARD", "detail": {"card": {"number": "5555555555554444"}}},
                  "customer_payer": {"first_name": "Real", "document": {"document_number": "123"}},
                  "unknown_future_field": {"pan": "4242424242424242"}
                }
                """.trimIndent(),
            )

        val sanitized = sanitizer.sanitize(prodRequest, criteria)

        assertThat(sanitized["description"].asText()).isEqualTo("order 1")
        assertThat(sanitized["additional_data"]["order"]["items"].asInt()).isEqualTo(2)
        assertThat(sanitized["merchant_order_id"].asText()).isEqualTo("m-1")
        assertThat(sanitized.has("payment_method")).isFalse
        assertThat(sanitized.has("customer_payer")).isFalse
        assertThat(sanitized.has("unknown_future_field")).isFalse
        assertThat(sanitized.toString()).doesNotContain("4242424242424242")
        assertThat(sanitized.toString()).doesNotContain("5555555555554444")
    }

    @Test
    fun `overrides country and currency with the requested combination`() {
        val prodRequest = objectMapper.readTree("""{"country":"CO","amount":{"value":250.5,"currency":"COP"}}""")

        val sanitized = sanitizer.sanitize(prodRequest, criteria)

        assertThat(sanitized["country"].asText()).isEqualTo("BR")
        assertThat(sanitized["amount"]["currency"].asText()).isEqualTo("BRL")
        assertThat(sanitized["amount"]["value"].asDouble()).isEqualTo(250.5)
    }

    @Test
    fun `defaults amount value when production request has none`() {
        val sanitized = sanitizer.sanitize(objectMapper.readTree("{}"), criteria)

        assertThat(sanitized["amount"]["value"].asInt()).isEqualTo(100)
        assertThat(sanitized["amount"]["currency"].asText()).isEqualTo("BRL")
    }

    @Test
    fun `detects customer presence in production request`() {
        val withCustomer = objectMapper.readTree("""{"customer_payer":{"first_name":"Real"}}""")
        val withoutCustomer = objectMapper.readTree("""{"customer_payer":{}}""")

        assertThat(sanitizer.hasCustomer(withCustomer)).isTrue
        assertThat(sanitizer.hasCustomer(withoutCustomer)).isFalse
        assertThat(sanitizer.hasCustomer(objectMapper.readTree("{}"))).isFalse
    }
}
