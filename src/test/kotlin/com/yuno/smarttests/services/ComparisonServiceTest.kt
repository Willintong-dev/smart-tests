package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ComparisonServiceTest {
    private val objectMapper = ObjectMapper().registerKotlinModule()
    private val service = ComparisonService(objectMapper)

    @Test
    fun `identical key fields verdict match`() {
        val prod = objectMapper.readTree("""{"status":"SUCCEEDED","response_code":"00","response_message":"approved"}""")
        val staging = objectMapper.readTree("""{"status":"SUCCEEDED","response_code":"00","response_message":"approved"}""")

        val comparison = service.compare(prod, staging)

        assertThat(comparison["verdict"].asText()).isEqualTo("MATCH")
        val statusField = comparison["fields"].first { it["field"].asText() == "status" }
        assertThat(statusField["result"].asText()).isEqualTo("MATCH")
    }

    @Test
    fun `different field values verdict mismatch`() {
        val prod = objectMapper.readTree("""{"status":"SUCCEEDED","response_code":"00"}""")
        val staging = objectMapper.readTree("""{"status":"DECLINED","response_code":"00"}""")

        val comparison = service.compare(prod, staging)

        assertThat(comparison["verdict"].asText()).isEqualTo("MISMATCH")
        val statusField = comparison["fields"].first { it["field"].asText() == "status" }
        assertThat(statusField["result"].asText()).isEqualTo("MISMATCH")
        assertThat(statusField["prod"].asText()).isEqualTo("SUCCEEDED")
        assertThat(statusField["staging"].asText()).isEqualTo("DECLINED")
    }

    @Test
    fun `fields absent on one side report missing without breaking the match`() {
        val prod = objectMapper.readTree("""{"status":"SUCCEEDED","sub_status":"APPROVED"}""")
        val staging = objectMapper.readTree("""{"status":"SUCCEEDED"}""")

        val comparison = service.compare(prod, staging)

        assertThat(comparison["verdict"].asText()).isEqualTo("MATCH")
        val subStatusField = comparison["fields"].first { it["field"].asText() == "sub_status" }
        assertThat(subStatusField["result"].asText()).isEqualTo("MISSING")
    }

    @Test
    fun `null staging response reports all fields missing`() {
        val prod = objectMapper.readTree("""{"status":"SUCCEEDED"}""")

        val comparison = service.compare(prod, null)

        assertThat(comparison["verdict"].asText()).isEqualTo("MATCH")
        comparison["fields"].forEach { field ->
            assertThat(field["result"].asText()).isEqualTo("MISSING")
        }
    }
}
