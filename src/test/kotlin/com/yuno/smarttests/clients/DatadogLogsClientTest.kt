package com.yuno.smarttests.clients

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.equalTo
import com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath
import com.github.tomakehurst.wiremock.client.WireMock.post
import com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import com.yuno.smarttests.config.DatadogProperties
import com.yuno.smarttests.domains.clients.LogEnvironment
import com.yuno.smarttests.domains.exceptions.SearchException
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
class DatadogLogsClientTest {
    private val server = WireMockServer(wireMockConfig().dynamicPort())
    private lateinit var client: DatadogLogsClient

    @BeforeAll
    fun start() {
        server.start()
        val properties =
            DatadogProperties(
                baseUrl = server.baseUrl(),
                apiKey = "api-key",
                applicationKey = "app-key",
                prodIndexes = "main",
                stagingIndexes = "staging",
                searchWindowDays = 7,
                connectTimeoutMillis = 1000,
                readTimeoutMillis = 2000,
            )
        val restClient =
            RestClient
                .builder()
                .baseUrl(server.baseUrl())
                .requestFactory(SimpleClientHttpRequestFactory())
                .defaultHeader("DD-API-KEY", properties.apiKey)
                .defaultHeader("DD-APPLICATION-KEY", properties.applicationKey)
                .build()
        client = DatadogLogsClient(restClient, properties)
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
    fun `searches with auth headers environment scoped query and prod indexes`() {
        server.stubFor(
            post(urlEqualTo("/api/v2/logs/events/search")).willReturn(
                aResponse().withHeader("Content-Type", "application/json").withBody(
                    """
                    {"data":[{"id":"log-1","attributes":{"timestamp":"2026-07-28T10:00:00Z","attributes":{"trace_id":"t1"}}}]}
                    """.trimIndent(),
                ),
            ),
        )

        val events = client.search(LogEnvironment.PROD, "service:payment-rx-orc")

        assertThat(events).hasSize(1)
        assertThat(
            events
                .first()
                .attributes.attributes["trace_id"]
                .asText(),
        ).isEqualTo("t1")
        server.verify(
            postRequestedFor(urlEqualTo("/api/v2/logs/events/search"))
                .withHeader("DD-API-KEY", equalTo("api-key"))
                .withHeader("DD-APPLICATION-KEY", equalTo("app-key"))
                .withRequestBody(matchingJsonPath("$.filter.query", equalTo("service:payment-rx-orc env:prod")))
                .withRequestBody(matchingJsonPath("$.filter.indexes[0]", equalTo("main"))),
        )
    }

    @Test
    fun `staging environment uses staging indexes and stg env tag`() {
        server.stubFor(
            post(urlEqualTo("/api/v2/logs/events/search")).willReturn(
                aResponse().withHeader("Content-Type", "application/json").withBody("""{"data":[]}"""),
            ),
        )

        client.search(LogEnvironment.STAGING, "any")

        server.verify(
            postRequestedFor(urlEqualTo("/api/v2/logs/events/search"))
                .withRequestBody(matchingJsonPath("$.filter.query", equalTo("any env:stg")))
                .withRequestBody(matchingJsonPath("$.filter.indexes[0]", equalTo("staging"))),
        )
    }

    @Test
    fun `empty result returns empty list`() {
        server.stubFor(
            post(urlEqualTo("/api/v2/logs/events/search")).willReturn(
                aResponse().withHeader("Content-Type", "application/json").withBody("""{"data":[]}"""),
            ),
        )

        assertThat(client.search(LogEnvironment.PROD, "query")).isEmpty()
    }

    @Test
    fun `http error becomes search exception`() {
        server.stubFor(post(urlEqualTo("/api/v2/logs/events/search")).willReturn(aResponse().withStatus(500)))

        assertThatThrownBy { client.search(LogEnvironment.PROD, "query") }
            .isInstanceOf(SearchException::class.java)
    }
}
