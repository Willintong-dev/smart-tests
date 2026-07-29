package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import com.yuno.smarttests.domains.SearchCriteria
import org.springframework.stereotype.Component

@Component
class PaymentBodySanitizer(
    private val objectMapper: ObjectMapper,
) {
    private val allowedFields = setOf("description", "additional_data", "metadata", "merchant_order_id")

    fun sanitize(
        productionRequest: JsonNode,
        criteria: SearchCriteria,
    ): ObjectNode {
        val sanitized = objectMapper.createObjectNode()
        allowedFields.forEach { field ->
            val value = productionRequest.path(field)
            if (!value.isMissingNode && !value.isNull) {
                sanitized.set<JsonNode>(field, value.deepCopy())
            }
        }
        sanitized.put("country", criteria.country)
        sanitized.set<JsonNode>("amount", sanitizedAmount(productionRequest, criteria))
        return sanitized
    }

    fun hasCustomer(productionRequest: JsonNode): Boolean {
        val customer = productionRequest.path("customer_payer")
        return !customer.isMissingNode && !customer.isNull && !customer.isEmpty
    }

    private fun sanitizedAmount(
        productionRequest: JsonNode,
        criteria: SearchCriteria,
    ): ObjectNode {
        val amount = objectMapper.createObjectNode()
        val prodValue = productionRequest.path("amount").path("value")
        amount.set<JsonNode>("value", if (prodValue.isMissingNode || prodValue.isNull) amount.numberNode(100) else prodValue.deepCopy())
        amount.put("currency", criteria.currency)
        return amount
    }
}
