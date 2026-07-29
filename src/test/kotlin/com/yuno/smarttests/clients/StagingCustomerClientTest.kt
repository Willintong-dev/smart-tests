package com.yuno.smarttests.clients

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.equalTo
import com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath
import com.github.tomakehurst.wiremock.client.WireMock.post
import com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import com.yuno.smarttests.domains.exceptions.PreparationException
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
class StagingCustomerClientTest {
    private val server = WireMockServer(wireMockConfig().dynamicPort())
    private lateinit var client: StagingCustomerClient

    @BeforeAll
    fun start() {
        server.start()
        client =
            StagingCustomerClient(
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
    fun `creates synthetic customer without account header and returns its id`() {
        server.stubFor(
            post(urlEqualTo("/v1/customers")).willReturn(
                aResponse().withHeader("Content-Type", "application/json").withBody("""{"id":"cus-123"}"""),
            ),
        )

        val id = client.createTestCustomer("BR")

        assertThat(id).isEqualTo("cus-123")
        server.verify(
            postRequestedFor(urlEqualTo("/v1/customers"))
                .withoutHeader("X-Account-Code")
                .withRequestBody(matchingJsonPath("$.first_name", equalTo("Test")))
                .withRequestBody(matchingJsonPath("$.country", equalTo("BR")))
                .withRequestBody(matchingJsonPath("$.merchant_customer_id"))
                .withRequestBody(matchingJsonPath("$.email")),
        )
    }

    @Test
    fun `response without id fails preparation`() {
        server.stubFor(
            post(urlEqualTo("/v1/customers")).willReturn(
                aResponse().withHeader("Content-Type", "application/json").withBody("""{"code":"x"}"""),
            ),
        )

        assertThatThrownBy { client.createTestCustomer("BR") }
            .isInstanceOf(PreparationException::class.java)
            .hasMessageContaining("no id")
    }

    @Test
    fun `http error fails preparation`() {
        server.stubFor(post(urlEqualTo("/v1/customers")).willReturn(aResponse().withStatus(400)))

        assertThatThrownBy { client.createTestCustomer("BR") }
            .isInstanceOf(PreparationException::class.java)
    }
}
