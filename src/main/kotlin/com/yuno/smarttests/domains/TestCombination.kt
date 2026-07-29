package com.yuno.smarttests.domains

import com.fasterxml.jackson.databind.JsonNode
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.OffsetDateTime
import java.util.UUID

@Entity
@Table(name = "test_combination")
class TestCombination(
    @Id
    val id: UUID = UUID.randomUUID(),
    @Column(name = "test_run_id")
    val testRunId: UUID,
    val position: Int,
    @Column(name = "method_type")
    val methodType: String,
    val country: String,
    val currency: String,
    val provider: String,
    @Enumerated(EnumType.STRING)
    var status: CombinationStatus = CombinationStatus.PENDING,
    @Enumerated(EnumType.STRING)
    @Column(name = "failure_stage")
    var failureStage: FailureStage? = null,
    @Column(name = "failure_reason")
    var failureReason: String? = null,
    @Enumerated(EnumType.STRING)
    @Column(name = "match_quality")
    var matchQuality: MatchQuality? = null,
    @Column(name = "prod_payment_id")
    var prodPaymentId: String? = null,
    @Column(name = "prod_trace_id")
    var prodTraceId: String? = null,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "prod_request", columnDefinition = "jsonb")
    var prodRequest: JsonNode? = null,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "prod_gateway_response", columnDefinition = "jsonb")
    var prodGatewayResponse: JsonNode? = null,
    @Column(name = "staging_trace_id")
    var stagingTraceId: String? = null,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "staging_request", columnDefinition = "jsonb")
    var stagingRequest: JsonNode? = null,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "staging_gateway_response", columnDefinition = "jsonb")
    var stagingGatewayResponse: JsonNode? = null,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "staging_public_api_response", columnDefinition = "jsonb")
    var stagingPublicApiResponse: JsonNode? = null,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    var comparison: JsonNode? = null,
    @Column(name = "created_at")
    val createdAt: OffsetDateTime = OffsetDateTime.now(),
    @Column(name = "updated_at")
    var updatedAt: OffsetDateTime = OffsetDateTime.now(),
)
