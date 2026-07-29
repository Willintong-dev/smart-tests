package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.yuno.smarttests.clients.StagingCustomerClient
import com.yuno.smarttests.domains.SearchCriteria
import org.springframework.stereotype.Service

@Service
class RequestBuilderService(
    private val sanitizer: PaymentBodySanitizer,
    private val catalogSelectionService: CatalogSelectionService,
    private val stagingCustomerClient: StagingCustomerClient,
    private val objectMapper: ObjectMapper,
) {
    fun build(
        accountCode: String,
        criteria: SearchCriteria,
        productionRequest: JsonNode,
    ): JsonNode {
        val request = sanitizer.sanitize(productionRequest, criteria)
        request.put("account_id", accountCode)
        request.put("workflow", "DIRECT")
        val catalogEntry = catalogSelectionService.select(accountCode, criteria.methodType, criteria.country, criteria.currency)
        val paymentMethod = objectMapper.createObjectNode()
        paymentMethod.put("type", criteria.methodType)
        paymentMethod.set<JsonNode>("detail", instrumentDetail(criteria.methodType, catalogEntry.instrumentData))
        request.set<JsonNode>("payment_method", paymentMethod)
        if (sanitizer.hasCustomer(productionRequest)) {
            val customerId = stagingCustomerClient.createTestCustomer(criteria.country)
            val customer = objectMapper.createObjectNode()
            customer.put("id", customerId)
            request.set<JsonNode>("customer_payer", customer)
        }
        return request
    }

    private fun instrumentDetail(
        methodType: String,
        instrumentData: JsonNode,
    ): JsonNode {
        if (!methodType.equals("CARD", ignoreCase = true)) {
            return instrumentData.deepCopy()
        }
        val card = objectMapper.createObjectNode()
        card.set<JsonNode>("card_data", instrumentData.deepCopy())
        val detail = objectMapper.createObjectNode()
        detail.set<JsonNode>("card", card)
        return detail
    }
}
