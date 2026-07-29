package com.yuno.smarttests.domains.requests

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.fasterxml.jackson.databind.node.ObjectNode
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull

data class PaymentMethodRequest(
    @field:NotBlank
    val methodType: String = "",
    val country: String? = null,
    val currency: String? = null,
    @field:NotNull
    val instrumentData: JsonNode = ObjectNode(JsonNodeFactory.instance),
)
