package com.yuno.smarttests.domains

import com.fasterxml.jackson.databind.JsonNode
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.OffsetDateTime
import java.util.UUID

@Entity
@Table(name = "test_payment_method")
class TestPaymentMethod(
    @Id
    val id: UUID = UUID.randomUUID(),
    @Column(name = "account_code")
    val accountCode: String,
    @Column(name = "method_type")
    var methodType: String,
    var country: String? = null,
    var currency: String? = null,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "instrument_data", columnDefinition = "jsonb")
    var instrumentData: JsonNode,
    @Column(name = "created_at")
    val createdAt: OffsetDateTime = OffsetDateTime.now(),
    @Column(name = "updated_at")
    var updatedAt: OffsetDateTime = OffsetDateTime.now(),
)
