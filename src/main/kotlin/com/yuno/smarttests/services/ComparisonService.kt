package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.stereotype.Service

@Service
class ComparisonService(
    private val objectMapper: ObjectMapper,
) {
    private val comparedFields = listOf("status", "sub_status", "response_code", "response_message", "provider_status")

    fun compare(
        productionResponse: JsonNode,
        stagingResponse: JsonNode?,
    ): JsonNode {
        val fields = objectMapper.createArrayNode()
        var mismatch = false
        comparedFields.forEach { field ->
            val prodValue = textValue(productionResponse, field)
            val stagingValue = stagingResponse?.let { textValue(it, field) }
            val result =
                when {
                    prodValue == null && stagingValue == null -> "MISSING"
                    prodValue == null || stagingValue == null -> "MISSING"
                    prodValue == stagingValue -> "MATCH"
                    else -> "MISMATCH"
                }
            if (result == "MISMATCH") mismatch = true
            val entry = objectMapper.createObjectNode()
            entry.put("field", field)
            entry.put("prod", prodValue)
            entry.put("staging", stagingValue)
            entry.put("result", result)
            fields.add(entry)
        }
        val comparison = objectMapper.createObjectNode()
        comparison.put("verdict", if (mismatch) "MISMATCH" else "MATCH")
        comparison.set<JsonNode>("fields", fields)
        return comparison
    }

    private fun textValue(
        node: JsonNode,
        field: String,
    ): String? = node.path(field).takeIf { it.isValueNode && !it.isNull }?.asText()
}
