package com.yuno.smarttests.domains

import com.fasterxml.jackson.databind.ObjectMapper
import com.yuno.smarttests.domains.responses.summarize
import com.yuno.smarttests.domains.responses.toCombinationResult
import com.yuno.smarttests.domains.responses.toTestRunResponse
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class TestRunResponseMappingTest {
    private val objectMapper = ObjectMapper()

    private fun combination(
        status: CombinationStatus,
        withEvidence: Boolean = false,
    ): TestCombination {
        val run = TestRun(accountCode = "acc-1")
        return TestCombination(
            testRunId = run.id,
            position = 0,
            methodType = "CARD",
            country = "BR",
            currency = "BRL",
            provider = "stripe",
            status = status,
            matchQuality = if (withEvidence) MatchQuality.EXACT else null,
            prodPaymentId = if (withEvidence) "prod-1" else null,
            prodTraceId = if (withEvidence) "trace-1" else null,
            prodRequest = if (withEvidence) objectMapper.readTree("""{"description":"prod"}""") else null,
            prodGatewayResponse = if (withEvidence) objectMapper.readTree("""{"status":"SUCCEEDED"}""") else null,
            stagingTraceId = if (withEvidence) "stg-trace" else null,
            stagingRequest = if (withEvidence) objectMapper.readTree("""{"amount":1}""") else null,
            stagingGatewayResponse = if (withEvidence) objectMapper.readTree("""{"status":"SUCCEEDED"}""") else null,
            stagingPublicApiResponse = if (withEvidence) objectMapper.readTree("""{"code":"pay-1"}""") else null,
            comparison = if (withEvidence) objectMapper.readTree("""{"verdict":"MATCH"}""") else null,
        )
    }

    @Test
    fun `summary counts each terminal state separately`() {
        val combinations =
            listOf(
                combination(CombinationStatus.COMPLETED),
                combination(CombinationStatus.NO_MATCH),
                combination(CombinationStatus.FAILED),
                combination(CombinationStatus.SEARCHING),
            )

        val summary = summarize(combinations)

        assertThat(summary.total).isEqualTo(4)
        assertThat(summary.completed).isEqualTo(1)
        assertThat(summary.noMatch).isEqualTo(1)
        assertThat(summary.failed).isEqualTo(1)
    }

    @Test
    fun `completed combination maps both environments and comparison`() {
        val result = toCombinationResult(combination(CombinationStatus.COMPLETED, withEvidence = true))

        assertThat(result.searchCriteria.methodType).isEqualTo("CARD")
        assertThat(result.matchQuality).isEqualTo("EXACT")
        assertThat(result.production!!.traceId).isEqualTo("trace-1")
        assertThat(result.production!!.providerResponse!!["status"].asText()).isEqualTo("SUCCEEDED")
        assertThat(result.production!!.publicApiResponse).isNull()
        assertThat(result.staging!!.traceId).isEqualTo("stg-trace")
        assertThat(result.staging!!.publicApiResponse!!["code"].asText()).isEqualTo("pay-1")
        assertThat(result.comparison!!["verdict"].asText()).isEqualTo("MATCH")
    }

    @Test
    fun `no match combination exposes criteria without evidence blocks`() {
        val result = toCombinationResult(combination(CombinationStatus.NO_MATCH))

        assertThat(result.status).isEqualTo("NO_MATCH")
        assertThat(result.production).isNull()
        assertThat(result.staging).isNull()
        assertThat(result.comparison).isNull()
    }

    @Test
    fun `run response aggregates status summary and results`() {
        val run = TestRun(accountCode = "acc-1", status = TestRunStatus.COMPLETED)
        val response = toTestRunResponse(run, listOf(combination(CombinationStatus.COMPLETED, withEvidence = true)))

        assertThat(response.testRunId).isEqualTo(run.id)
        assertThat(response.status).isEqualTo("COMPLETED")
        assertThat(response.summary.completed).isEqualTo(1)
        assertThat(response.results).hasSize(1)
    }
}
