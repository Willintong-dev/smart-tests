package com.yuno.smarttests.domains.responses

import com.fasterxml.jackson.databind.JsonNode
import com.yuno.smarttests.domains.CombinationStatus
import com.yuno.smarttests.domains.TestCombination
import com.yuno.smarttests.domains.TestRun
import java.time.OffsetDateTime
import java.util.UUID

data class CreateTestRunResponse(
    val testRunId: UUID,
    val status: String,
)

data class TestRunSummary(
    val total: Int,
    val completed: Int,
    val noMatch: Int,
    val failed: Int,
)

data class SearchCriteriaResponse(
    val methodType: String,
    val country: String,
    val currency: String,
    val provider: String,
)

data class EnvironmentEvidenceResponse(
    val traceId: String?,
    val request: JsonNode?,
    val providerResponse: JsonNode?,
    val publicApiResponse: JsonNode? = null,
)

data class CombinationResultResponse(
    val searchCriteria: SearchCriteriaResponse,
    val status: String,
    val matchQuality: String? = null,
    val failureStage: String? = null,
    val failureReason: String? = null,
    val production: EnvironmentEvidenceResponse? = null,
    val staging: EnvironmentEvidenceResponse? = null,
    val comparison: JsonNode? = null,
)

data class TestRunResponse(
    val testRunId: UUID,
    val status: String,
    val requestedAt: OffsetDateTime,
    val completedAt: OffsetDateTime?,
    val summary: TestRunSummary,
    val results: List<CombinationResultResponse>,
)

data class TestRunHistoryEntry(
    val testRunId: UUID,
    val status: String,
    val requestedAt: OffsetDateTime,
    val completedAt: OffsetDateTime?,
    val summary: TestRunSummary,
)

fun toTestRunResponse(
    run: TestRun,
    combinations: List<TestCombination>,
): TestRunResponse =
    TestRunResponse(
        testRunId = run.id,
        status = run.status.name,
        requestedAt = run.requestedAt,
        completedAt = run.completedAt,
        summary = summarize(combinations),
        results = combinations.map(::toCombinationResult),
    )

fun toHistoryEntry(
    run: TestRun,
    combinations: List<TestCombination>,
): TestRunHistoryEntry =
    TestRunHistoryEntry(
        testRunId = run.id,
        status = run.status.name,
        requestedAt = run.requestedAt,
        completedAt = run.completedAt,
        summary = summarize(combinations),
    )

fun summarize(combinations: List<TestCombination>): TestRunSummary =
    TestRunSummary(
        total = combinations.size,
        completed = combinations.count { it.status == CombinationStatus.COMPLETED },
        noMatch = combinations.count { it.status == CombinationStatus.NO_MATCH },
        failed = combinations.count { it.status == CombinationStatus.FAILED },
    )

fun toCombinationResult(combination: TestCombination): CombinationResultResponse =
    CombinationResultResponse(
        searchCriteria =
            SearchCriteriaResponse(
                methodType = combination.methodType,
                country = combination.country,
                currency = combination.currency,
                provider = combination.provider,
            ),
        status = combination.status.name,
        matchQuality = combination.matchQuality?.name,
        failureStage = combination.failureStage?.name,
        failureReason = combination.failureReason,
        production =
            combination.prodTraceId?.let {
                EnvironmentEvidenceResponse(
                    traceId = it,
                    request = combination.prodRequest,
                    providerResponse = combination.prodGatewayResponse,
                )
            },
        staging =
            combination.stagingRequest?.let {
                EnvironmentEvidenceResponse(
                    traceId = combination.stagingTraceId,
                    request = it,
                    providerResponse = combination.stagingGatewayResponse,
                    publicApiResponse = combination.stagingPublicApiResponse,
                )
            },
        comparison = combination.comparison,
    )
