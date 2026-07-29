package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.ObjectMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ProductionEvidenceRedactorTest {
    private val objectMapper = ObjectMapper()
    private val redactor = ProductionEvidenceRedactor()

    @Test
    fun `removes customer and personal fields at any nesting level`() {
        val evidence =
            objectMapper.readTree(
                """
                {
                  "amount": {"value": 100, "currency": "BRL"},
                  "country": "BR",
                  "customer_payer": {"email": "real@user.com", "ip_address": "1.2.3.4"},
                  "payment_method": {
                    "type": "CARD",
                    "detail": {"card": {"card_data": {"holder_name": "Real Person", "iin": "41111600", "brand": "VISA"}}}
                  },
                  "transactions": [{"provider_data": {"raw_response": {"customer": {"email": "real@user.com"}, "status": "OK"}}}]
                }
                """.trimIndent(),
            )

        val redacted = redactor.redact(evidence)

        val serialized = redacted.toString()
        assertThat(serialized).doesNotContain("real@user.com", "1.2.3.4", "Real Person", "customer_payer", "customer")
        assertThat(redacted["amount"]["value"].asInt()).isEqualTo(100)
        assertThat(redacted["payment_method"]["detail"]["card"]["card_data"]["brand"].asText()).isEqualTo("VISA")
        assertThat(redacted["transactions"][0]["provider_data"]["raw_response"]["status"].asText()).isEqualTo("OK")
    }

    @Test
    fun `does not mutate the original evidence`() {
        val evidence = objectMapper.readTree("""{"customer_payer":{"email":"real@user.com"},"country":"BR"}""")

        redactor.redact(evidence)

        assertThat(evidence["customer_payer"]["email"].asText()).isEqualTo("real@user.com")
    }
}
