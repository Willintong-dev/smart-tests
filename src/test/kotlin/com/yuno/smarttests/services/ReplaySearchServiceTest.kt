package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.ObjectMapper
import com.yuno.smarttests.clients.DatadogLogsClient
import com.yuno.smarttests.domains.MatchQuality
import com.yuno.smarttests.domains.SearchCriteria
import com.yuno.smarttests.domains.clients.DatadogLogEvent
import com.yuno.smarttests.domains.clients.DatadogLogEventAttributes
import com.yuno.smarttests.domains.clients.LogEnvironment
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime

class ReplaySearchServiceTest {
    private val objectMapper = ObjectMapper()
    private val client = mockk<DatadogLogsClient>()
    private val service = ReplaySearchService(client, PublicApiPaymentLogParser(objectMapper))
    private val criteria = SearchCriteria(methodType = "CARD", country = "BR", currency = "BRL", provider = "stripe")
    private val baseTime = OffsetDateTime.parse("2026-07-28T10:00:00Z")

    private fun paymentEvent(
        paymentId: String,
        traceId: String,
        status: String = "SUCCEEDED",
        provider: String = "STRIPE",
        country: String = "BR",
        currency: String = "BRL",
        methodType: String = "CARD",
        minutesAgo: Long = 0,
        withProviderData: Boolean = true,
    ): DatadogLogEvent {
        val requestBody =
            """{"description":"prod payment","country":"$country","amount":{"value":100,"currency":"$currency"},""" +
                """"customer_payer":{"email":"payer@prod.com"},"payment_method":{"token":"tok-1"}}"""
        val providerData = if (withProviderData) """"provider_data":{"id":"$provider","status":"SUCCESS"},""" else ""
        val responseBody =
            """{"id":"$paymentId","status":"$status","country":"$country","amount":{"value":100,"currency":"$currency"},""" +
                """"payment_method":{"type":"$methodType"},"transactions":{$providerData"provider_id":"$provider"}}"""
        val root = objectMapper.createObjectNode()
        root.put("trace_id", traceId)
        val httpAttributes = root.putObject("attributes")
        httpAttributes.putObject("request").put("body", requestBody)
        httpAttributes.putObject("response").put("body", responseBody)
        return DatadogLogEvent(
            id = paymentId,
            attributes = DatadogLogEventAttributes(timestamp = baseTime.minusMinutes(minutesAgo), attributes = root),
        )
    }

    private fun stubExact(events: List<DatadogLogEvent>) {
        every { client.search(LogEnvironment.PROD, match { "*BRL*" in it }) } returns events
    }

    private fun stubRelaxedCurrency(events: List<DatadogLogEvent>) {
        every { client.search(LogEnvironment.PROD, match { "*BRL*" !in it && "*BR*" in it }) } returns events
    }

    private fun stubRelaxedCountryCurrency(events: List<DatadogLogEvent>) {
        every { client.search(LogEnvironment.PROD, match { "*BR*" !in it }) } returns events
    }

    @Test
    fun `finds exact match with evidence extracted from the public api log`() {
        stubExact(listOf(paymentEvent("p1", "t1")))

        val evidence = service.findProductionPayment(criteria, emptySet())

        assertThat(evidence).isNotNull
        assertThat(evidence!!.paymentId).isEqualTo("p1")
        assertThat(evidence.traceId).isEqualTo("t1")
        assertThat(evidence.matchQuality).isEqualTo(MatchQuality.EXACT)
        assertThat(evidence.request["description"].asText()).isEqualTo("prod payment")
        assertThat(evidence.gatewayResponse["id"].asText()).isEqualTo("STRIPE")
    }

    @Test
    fun `matches provider case insensitively against the response payload`() {
        stubExact(listOf(paymentEvent("p1", "t1", provider = "STRIPE")))

        val evidence = service.findProductionPayment(criteria.copy(provider = "Stripe"), emptySet())

        assertThat(evidence!!.paymentId).isEqualTo("p1")
    }

    @Test
    fun `discards search hits whose payload does not satisfy the criteria`() {
        stubExact(listOf(paymentEvent("other-provider", "t1", provider = "NUVEI")))
        stubRelaxedCurrency(emptyList())
        stubRelaxedCountryCurrency(emptyList())

        assertThat(service.findProductionPayment(criteria, emptySet())).isNull()
    }

    @Test
    fun `falls back to relaxed tier when exact has no results`() {
        stubExact(emptyList())
        stubRelaxedCurrency(listOf(paymentEvent("p2", "t2", currency = "USD")))

        val evidence = service.findProductionPayment(criteria, emptySet())

        assertThat(evidence!!.matchQuality).isEqualTo(MatchQuality.RELAXED_CURRENCY)
        assertThat(evidence.paymentId).isEqualTo("p2")
    }

    @Test
    fun `relaxed country tier ignores country and currency but keeps provider and method`() {
        stubExact(emptyList())
        stubRelaxedCurrency(emptyList())
        stubRelaxedCountryCurrency(listOf(paymentEvent("p3", "t3", country = "MX", currency = "MXN")))

        val evidence = service.findProductionPayment(criteria, emptySet())

        assertThat(evidence!!.matchQuality).isEqualTo(MatchQuality.RELAXED_COUNTRY_CURRENCY)
        assertThat(evidence.paymentId).isEqualTo("p3")
    }

    @Test
    fun `excludes payments already used in the run`() {
        stubExact(listOf(paymentEvent("used", "t-used"), paymentEvent("fresh", "t-fresh", minutesAgo = 5)))

        val evidence = service.findProductionPayment(criteria, setOf("used"))

        assertThat(evidence!!.paymentId).isEqualTo("fresh")
    }

    @Test
    fun `prefers approved payments over more recent declined ones`() {
        stubExact(
            listOf(
                paymentEvent("recent-declined", "t-d", status = "DECLINED", minutesAgo = 0),
                paymentEvent("older-approved", "t-a", status = "SUCCEEDED", minutesAgo = 30),
            ),
        )

        val evidence = service.findProductionPayment(criteria, emptySet())

        assertThat(evidence!!.paymentId).isEqualTo("older-approved")
    }

    @Test
    fun `discards candidates without provider response data`() {
        stubExact(listOf(paymentEvent("incomplete", "t-i", withProviderData = false)))
        stubRelaxedCurrency(emptyList())
        stubRelaxedCountryCurrency(emptyList())

        assertThat(service.findProductionPayment(criteria, emptySet())).isNull()
    }

    @Test
    fun `returns null when no tier finds candidates`() {
        every { client.search(LogEnvironment.PROD, any()) } returns emptyList()

        assertThat(service.findProductionPayment(criteria, emptySet())).isNull()
    }
}
