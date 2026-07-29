package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.ObjectMapper
import com.yuno.smarttests.clients.DatadogLogsClient
import com.yuno.smarttests.clients.StagingPaymentClient
import com.yuno.smarttests.clients.StagingPaymentResult
import com.yuno.smarttests.config.YunoStagingProperties
import com.yuno.smarttests.domains.clients.DatadogLogEvent
import com.yuno.smarttests.domains.clients.DatadogLogEventAttributes
import com.yuno.smarttests.domains.clients.LogEnvironment
import com.yuno.smarttests.domains.exceptions.SearchException
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime

class StagingExecutionServiceTest {
    private val objectMapper = ObjectMapper()
    private val paymentClient = mockk<StagingPaymentClient>()
    private val logsClient = mockk<DatadogLogsClient>()
    private val properties =
        YunoStagingProperties(
            baseUrl = "https://staging.test",
            publicKey = "pk",
            privateKey = "sk",
            connectTimeoutMillis = 1000,
            readTimeoutMillis = 2000,
            evidencePollAttempts = 3,
            evidencePollDelayMillis = 0,
        )
    private val service = StagingExecutionService(paymentClient, logsClient, PublicApiPaymentLogParser(objectMapper), properties)
    private val stagingRequest = objectMapper.readTree("""{"amount":{"value":100,"currency":"BRL"}}""")

    private fun publicApiEvent(paymentCode: String): DatadogLogEvent {
        val responseBody =
            """{"id":"$paymentCode","status":"SUCCEEDED",""" +
                """"transactions":{"provider_id":"STRIPE","provider_data":{"id":"STRIPE","status":"SUCCEEDED"}}}"""
        val root = objectMapper.createObjectNode()
        root.put("trace_id", "stg-trace")
        val httpAttributes = root.putObject("attributes")
        httpAttributes.putObject("request").put("body", """{"amount":{"value":100,"currency":"BRL"}}""")
        httpAttributes.putObject("response").put("body", responseBody)
        return DatadogLogEvent(
            id = "log-1",
            attributes = DatadogLogEventAttributes(timestamp = OffsetDateTime.parse("2026-07-28T10:00:00Z"), attributes = root),
        )
    }

    @Test
    fun `uses provider data and trace header from the payment response without polling datadog`() {
        val response =
            objectMapper.readTree(
                """{"id":"pay-0","status":"SUCCEEDED","transactions":{"provider_id":"STRIPE","provider_data":{"id":"STRIPE","status":"SUCCEEDED"}}}""",
            )
        every { paymentClient.createPayment(stagingRequest) } returns
            StagingPaymentResult("pay-0", response, traceId = "header-trace")

        val evidence = service.execute(stagingRequest)

        assertThat(evidence.gatewayResponse!!["id"].asText()).isEqualTo("STRIPE")
        assertThat(evidence.traceId).isEqualTo("header-trace")
        verify(exactly = 0) { logsClient.search(any(), any(), any()) }
    }

    @Test
    fun `reads provider data when the response carries transactions as a list`() {
        val response =
            objectMapper.readTree(
                """{"id":"pay-0","transactions":[{"provider_data":{"id":"DLOCAL","status":"SUCCEEDED"}}]}""",
            )
        every { paymentClient.createPayment(stagingRequest) } returns
            StagingPaymentResult("pay-0", response, traceId = "header-trace")

        val evidence = service.execute(stagingRequest)

        assertThat(evidence.gatewayResponse!!["id"].asText()).isEqualTo("DLOCAL")
        verify(exactly = 0) { logsClient.search(any(), any(), any()) }
    }

    @Test
    fun `falls back to datadog polling when the response has no provider data`() {
        every { paymentClient.createPayment(stagingRequest) } returns
            StagingPaymentResult("pay-1", objectMapper.readTree("""{"code":"pay-1","status":"SUCCEEDED"}"""))
        every { logsClient.search(LogEnvironment.STAGING, match { "pay-1" in it }, 1) } returns listOf(publicApiEvent("pay-1"))

        val evidence = service.execute(stagingRequest)

        assertThat(evidence.publicApiResponse["status"].asText()).isEqualTo("SUCCEEDED")
        assertThat(evidence.gatewayResponse!!["status"].asText()).isEqualTo("SUCCEEDED")
        assertThat(evidence.traceId).isEqualTo("stg-trace")
        assertThat(evidence.request).isEqualTo(stagingRequest)
    }

    @Test
    fun `polls staging logs until the public api log appears`() {
        every { paymentClient.createPayment(stagingRequest) } returns
            StagingPaymentResult("pay-2", objectMapper.readTree("""{"code":"pay-2"}"""))
        every { logsClient.search(LogEnvironment.STAGING, match { "pay-2" in it }, 1) } returnsMany
            listOf(emptyList(), emptyList(), listOf(publicApiEvent("pay-2")))

        val evidence = service.execute(stagingRequest)

        assertThat(evidence.traceId).isEqualTo("stg-trace")
        verify(exactly = 3) { logsClient.search(LogEnvironment.STAGING, any(), 1) }
    }

    @Test
    fun `returns evidence without provider data when log never appears`() {
        every { paymentClient.createPayment(stagingRequest) } returns
            StagingPaymentResult("pay-3", objectMapper.readTree("""{"code":"pay-3"}"""))
        every { logsClient.search(LogEnvironment.STAGING, any(), 1) } returns emptyList()

        val evidence = service.execute(stagingRequest)

        assertThat(evidence.gatewayResponse).isNull()
        assertThat(evidence.traceId).isNull()
        verify(exactly = 3) { logsClient.search(LogEnvironment.STAGING, any(), 1) }
    }

    @Test
    fun `skips log correlation when public api returns no payment code`() {
        every { paymentClient.createPayment(stagingRequest) } returns
            StagingPaymentResult(null, objectMapper.readTree("""{"status":"DECLINED"}"""))

        val evidence = service.execute(stagingRequest)

        assertThat(evidence.gatewayResponse).isNull()
        verify(exactly = 0) { logsClient.search(any(), any(), any()) }
    }

    @Test
    fun `search errors while polling do not abort the execution`() {
        every { paymentClient.createPayment(stagingRequest) } returns
            StagingPaymentResult("pay-4", objectMapper.readTree("""{"code":"pay-4"}"""))
        every { logsClient.search(LogEnvironment.STAGING, any(), 1) } throws SearchException("datadog down") andThenMany
            listOf(listOf(publicApiEvent("pay-4")))

        val evidence = service.execute(stagingRequest)

        assertThat(evidence.traceId).isEqualTo("stg-trace")
    }
}
