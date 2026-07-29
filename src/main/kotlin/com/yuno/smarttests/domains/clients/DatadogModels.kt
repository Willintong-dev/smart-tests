package com.yuno.smarttests.domains.clients

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.databind.JsonNode
import java.time.OffsetDateTime

enum class LogEnvironment {
    PROD,
    STAGING,
}

data class DatadogSearchRequest(
    val filter: DatadogSearchFilter,
    val page: DatadogSearchPage = DatadogSearchPage(),
)

data class DatadogSearchFilter(
    val query: String,
    val from: String,
    val to: String,
    val indexes: List<String>,
)

data class DatadogSearchPage(
    val limit: Int = 50,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class DatadogLogResponse(
    val data: List<DatadogLogEvent> = emptyList(),
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class DatadogLogEvent(
    val id: String,
    val attributes: DatadogLogEventAttributes,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class DatadogLogEventAttributes(
    val timestamp: OffsetDateTime,
    val attributes: JsonNode,
)
