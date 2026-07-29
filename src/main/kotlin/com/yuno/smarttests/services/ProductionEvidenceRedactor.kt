package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode
import org.springframework.stereotype.Component

@Component
class ProductionEvidenceRedactor {
    private val piiFields =
        setOf(
            "customer_payer",
            "customer",
            "email",
            "ip_address",
            "ip",
            "phone",
            "document",
            "first_name",
            "last_name",
            "holder_name",
            "billing_address",
            "shipping_address",
            "browser_info",
            "device_fingerprint",
            "device_fingerprints",
            "date_of_birth",
            "nationality",
            "gender",
        )

    fun redact(evidence: JsonNode): JsonNode {
        val copy = evidence.deepCopy<JsonNode>()
        removePiiFields(copy)
        return copy
    }

    private fun removePiiFields(node: JsonNode) {
        when (node) {
            is ObjectNode -> {
                node.remove(piiFields)
                node.properties().forEach { (_, value) -> removePiiFields(value) }
            }
            is ArrayNode -> node.forEach(::removePiiFields)
            else -> Unit
        }
    }
}
