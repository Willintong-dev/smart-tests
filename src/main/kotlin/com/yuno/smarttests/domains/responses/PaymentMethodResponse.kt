package com.yuno.smarttests.domains.responses

import com.fasterxml.jackson.databind.JsonNode
import com.yuno.smarttests.domains.TestPaymentMethod
import java.time.OffsetDateTime
import java.util.UUID

data class PaymentMethodResponse(
    val id: UUID,
    val methodType: String,
    val country: String?,
    val currency: String?,
    val instrumentData: JsonNode,
    val createdAt: OffsetDateTime,
    val updatedAt: OffsetDateTime,
)

fun toPaymentMethodResponse(entry: TestPaymentMethod): PaymentMethodResponse =
    PaymentMethodResponse(
        id = entry.id,
        methodType = entry.methodType,
        country = entry.country,
        currency = entry.currency,
        instrumentData = entry.instrumentData,
        createdAt = entry.createdAt,
        updatedAt = entry.updatedAt,
    )
