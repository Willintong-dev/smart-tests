package com.yuno.smarttests.services

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.yuno.smarttests.domains.clients.DatadogLogEvent
import org.springframework.stereotype.Component
import java.time.OffsetDateTime

data class PublicApiPaymentLog(
    val traceId: String,
    val requestBody: JsonNode,
    val responseBody: JsonNode,
    val timestamp: OffsetDateTime,
) {
    fun providerResponse(): JsonNode? =
        responseBody
            .path("transactions")
            .path("provider_data")
            .takeIf { !it.isMissingNode && !it.isNull }
}

@Component
class PublicApiPaymentLogParser(
    private val objectMapper: ObjectMapper,
) {
    fun parse(event: DatadogLogEvent): PublicApiPaymentLog? {
        val root = event.attributes.attributes
        val traceId = root.path("trace_id").takeIf { it.isTextual }?.asText() ?: return null
        val httpAttributes = root.path("attributes")
        val requestBody = parseSerializedBody(httpAttributes.path("request").path("body")) ?: return null
        val responseBody = parseSerializedBody(httpAttributes.path("response").path("body")) ?: return null
        return PublicApiPaymentLog(
            traceId = traceId,
            requestBody = requestBody,
            responseBody = responseBody,
            timestamp = event.attributes.timestamp,
        )
    }

    private fun parseSerializedBody(node: JsonNode): JsonNode? {
        if (!node.isTextual) return null
        return try {
            objectMapper.readTree(node.asText()).takeIf { it.isObject }
        } catch (exception: JacksonException) {
            null
        }
    }
}
