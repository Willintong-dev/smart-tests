package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.ObjectMapper
import com.yuno.smarttests.domains.clients.DatadogLogEvent
import com.yuno.smarttests.domains.clients.DatadogLogEventAttributes
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime

class PublicApiPaymentLogParserTest {
    private val objectMapper = ObjectMapper()
    private val parser = PublicApiPaymentLogParser(objectMapper)
    private val timestamp = OffsetDateTime.parse("2026-07-29T10:00:00Z")

    private fun event(
        traceId: String? = "trace-1",
        requestBody: String? = """{"country":"BR"}""",
        responseBody: String? = """{"id":"pay-1","transactions":{"provider_data":{"id":"STRIPE","status":"SUCCESS"}}}""",
    ): DatadogLogEvent {
        val root = objectMapper.createObjectNode()
        traceId?.let { root.put("trace_id", it) }
        val httpAttributes = root.putObject("attributes")
        requestBody?.let { httpAttributes.putObject("request").put("body", it) }
        responseBody?.let { httpAttributes.putObject("response").put("body", it) }
        return DatadogLogEvent(id = "log-1", attributes = DatadogLogEventAttributes(timestamp = timestamp, attributes = root))
    }

    @Test
    fun `parses trace id and deserializes request and response bodies`() {
        val log = parser.parse(event())

        assertThat(log).isNotNull
        assertThat(log!!.traceId).isEqualTo("trace-1")
        assertThat(log.requestBody["country"].asText()).isEqualTo("BR")
        assertThat(log.responseBody["id"].asText()).isEqualTo("pay-1")
        assertThat(log.timestamp).isEqualTo(timestamp)
    }

    @Test
    fun `exposes the provider response nested in the transactions node`() {
        val log = parser.parse(event())

        assertThat(log!!.providerResponse()!!["id"].asText()).isEqualTo("STRIPE")
    }

    @Test
    fun `returns null provider response when transactions carry no provider data`() {
        val log = parser.parse(event(responseBody = """{"id":"pay-1","transactions":{"provider_id":"STRIPE"}}"""))

        assertThat(log!!.providerResponse()).isNull()
    }

    @Test
    fun `discards logs without trace id`() {
        assertThat(parser.parse(event(traceId = null))).isNull()
    }

    @Test
    fun `discards logs without request or response body`() {
        assertThat(parser.parse(event(requestBody = null))).isNull()
        assertThat(parser.parse(event(responseBody = null))).isNull()
    }

    @Test
    fun `discards logs whose body is not valid json`() {
        assertThat(parser.parse(event(requestBody = "not-json"))).isNull()
    }
}
