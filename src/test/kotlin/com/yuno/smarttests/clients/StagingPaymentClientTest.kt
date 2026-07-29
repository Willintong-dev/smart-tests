package com.yuno.smarttests.clients

import com.fasterxml.jackson.databind.ObjectMapper
import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.equalTo
import com.github.tomakehurst.wiremock.client.WireMock.matching
import com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath
import com.github.tomakehurst.wiremock.client.WireMock.post
import com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import com.yuno.smarttests.domains.exceptions.ExecutionException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestClient

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StagingPaymentClientTest {
    private val server = WireMockServer(wireMockConfig().dynamicPort())
    private val objectMapper = ObjectMapper()
    private lateinit var client: StagingPaymentClient

    @BeforeAll
    fun start() {
        server.start()
        client =
            StagingPaymentClient(
                RestClient
                    .builder()
                    .baseUrl(server.baseUrl())
                    .requestFactory(SimpleClientHttpRequestFactory())
                    .build(),
            )
    }

    @AfterAll
    fun stop() {
        server.stop()
    }

    @BeforeEach
    fun reset() {
        server.resetAll()
    }

    @Test
    fun `executes payment and captures the payment id trace header and full response`() {
        server.stubFor(
            post(urlEqualTo("/v1/payments")).willReturn(
                aResponse()
                    .withHeader("Content-Type", "application/json")
                    .withHeader("x-trace-id", "stg-trace-9")
                    .withBody("""{"id":"pay-9","status":"SUCCEEDED"}"""),
            ),
        )

        val result = client.createPayment(objectMapper.readTree("""{"amount":{"value":100,"currency":"BRL"}}"""))

        assertThat(result.paymentCode).isEqualTo("pay-9")
        assertThat(result.traceId).isEqualTo("stg-trace-9")
        assertThat(result.publicApiResponse["status"].asText()).isEqualTo("SUCCEEDED")
        server.verify(
            postRequestedFor(urlEqualTo("/v1/payments"))
                .withoutHeader("X-Account-Code")
                .withHeader("X-Idempotency-Key", matching(".+"))
                .withRequestBody(matchingJsonPath("$.amount.value", equalTo("100"))),
        )
    }

    @Test
    fun `falls back to the code field when the response has no id`() {
        server.stubFor(
            post(urlEqualTo("/v1/payments")).willReturn(
                aResponse().withHeader("Content-Type", "application/json").withBody("""{"code":"pay-8"}"""),
            ),
        )

        val result = client.createPayment(objectMapper.readTree("{}"))

        assertThat(result.paymentCode).isEqualTo("pay-8")
    }

    @Test
    fun `response without id or code still returns public api response`() {
        server.stubFor(
            post(urlEqualTo("/v1/payments")).willReturn(
                aResponse().withHeader("Content-Type", "application/json").withBody("""{"status":"DECLINED"}"""),
            ),
        )

        val result = client.createPayment(objectMapper.readTree("{}"))

        assertThat(result.paymentCode).isNull()
        assertThat(result.traceId).isNull()
        assertThat(result.publicApiResponse["status"].asText()).isEqualTo("DECLINED")
    }

    @Test
    fun `http error becomes execution exception with status detail`() {
        server.stubFor(post(urlEqualTo("/v1/payments")).willReturn(aResponse().withStatus(422).withBody("invalid")))

        assertThatThrownBy { client.createPayment(objectMapper.readTree("{}")) }
            .isInstanceOf(ExecutionException::class.java)
            .hasMessageContaining("422")
    }
}
