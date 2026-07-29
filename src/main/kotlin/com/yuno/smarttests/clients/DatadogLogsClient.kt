package com.yuno.smarttests.clients

import com.yuno.smarttests.config.DatadogProperties
import com.yuno.smarttests.domains.clients.DatadogLogEvent
import com.yuno.smarttests.domains.clients.DatadogLogResponse
import com.yuno.smarttests.domains.clients.DatadogSearchFilter
import com.yuno.smarttests.domains.clients.DatadogSearchPage
import com.yuno.smarttests.domains.clients.DatadogSearchRequest
import com.yuno.smarttests.domains.clients.LogEnvironment
import com.yuno.smarttests.domains.exceptions.SearchException
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import java.time.OffsetDateTime

@Component
class DatadogLogsClient(
    @Qualifier("datadogRestClient") private val restClient: RestClient,
    private val properties: DatadogProperties,
) {
    fun search(
        environment: LogEnvironment,
        query: String,
        limit: Int = 50,
    ): List<DatadogLogEvent> {
        val now = OffsetDateTime.now()
        val request =
            DatadogSearchRequest(
                filter =
                    DatadogSearchFilter(
                        query = "$query ${environmentTag(environment)}",
                        from = now.minusDays(properties.searchWindowDays).toString(),
                        to = now.toString(),
                        indexes = indexesFor(environment),
                    ),
                page = DatadogSearchPage(limit = limit),
            )
        return try {
            restClient
                .post()
                .uri("/api/v2/logs/events/search")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(DatadogLogResponse::class.java)
                ?.data
                .orEmpty()
        } catch (exception: RestClientException) {
            throw SearchException("Datadog log search failed for environment $environment", exception)
        }
    }

    private fun indexesFor(environment: LogEnvironment): List<String> =
        when (environment) {
            LogEnvironment.PROD -> properties.prodIndexes.split(",")
            LogEnvironment.STAGING -> properties.stagingIndexes.split(",")
        }

    private fun environmentTag(environment: LogEnvironment): String =
        when (environment) {
            LogEnvironment.PROD -> "env:prod"
            LogEnvironment.STAGING -> "env:stg"
        }
}
