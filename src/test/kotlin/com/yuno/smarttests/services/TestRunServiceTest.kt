package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.ObjectMapper
import com.yuno.smarttests.domains.CombinationStatus
import com.yuno.smarttests.domains.FailureStage
import com.yuno.smarttests.domains.MatchQuality
import com.yuno.smarttests.domains.TestCombination
import com.yuno.smarttests.domains.TestRun
import com.yuno.smarttests.domains.TestRunStatus
import com.yuno.smarttests.domains.exceptions.ExecutionException
import com.yuno.smarttests.domains.exceptions.NotFoundException
import com.yuno.smarttests.domains.exceptions.PreparationException
import com.yuno.smarttests.domains.exceptions.ValidationException
import com.yuno.smarttests.domains.requests.CombinationRequest
import com.yuno.smarttests.domains.requests.CreateTestRunRequest
import com.yuno.smarttests.repositories.TestCombinationRepository
import com.yuno.smarttests.repositories.TestRunRepository
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.Optional
import java.util.UUID

class TestRunServiceTest {
    private val objectMapper = ObjectMapper()
    private val testRunRepository = mockk<TestRunRepository>()
    private val combinationRepository = mockk<TestCombinationRepository>()
    private val replaySearchService = mockk<ReplaySearchService>()
    private val requestBuilderService = mockk<RequestBuilderService>()
    private val stagingExecutionService = mockk<StagingExecutionService>()
    private val comparisonService = mockk<ComparisonService>()
    private val service =
        TestRunService(
            testRunRepository,
            combinationRepository,
            replaySearchService,
            requestBuilderService,
            stagingExecutionService,
            comparisonService,
            ProductionEvidenceRedactor(),
        )

    private val evidence =
        ProductionEvidence(
            paymentId = "prod-1",
            traceId = "trace-1",
            request = objectMapper.readTree("""{"description":"prod"}"""),
            gatewayResponse = objectMapper.readTree("""{"status":"SUCCEEDED"}"""),
            matchQuality = MatchQuality.EXACT,
        )

    @BeforeEach
    fun setUp() {
        every { testRunRepository.save(any()) } answers { firstArg() }
        every { combinationRepository.save(any()) } answers { firstArg() }
    }

    @Test
    fun `create persists run and combinations with effective provider`() {
        val request =
            CreateTestRunRequest(
                provider = "stripe",
                combinations =
                    listOf(
                        CombinationRequest(methodType = "CARD", country = "BR", currency = "BRL"),
                        CombinationRequest(methodType = "PIX", country = "BR", currency = "BRL", provider = "ebanx"),
                    ),
            )
        val savedCombinations = mutableListOf<TestCombination>()
        every { combinationRepository.save(capture(savedCombinations)) } answers { firstArg() }

        val run = service.createTestRun("acc-1", request)

        assertThat(run.status).isEqualTo(TestRunStatus.RECEIVED)
        assertThat(savedCombinations).hasSize(2)
        assertThat(savedCombinations[0].provider).isEqualTo("stripe")
        assertThat(savedCombinations[1].provider).isEqualTo("ebanx")
        assertThat(savedCombinations.map { it.position }).containsExactly(0, 1)
    }

    @Test
    fun `create rejects empty combinations`() {
        assertThatThrownBy { service.createTestRun("acc-1", CreateTestRunRequest(provider = "stripe")) }
            .isInstanceOf(ValidationException::class.java)
    }

    @Test
    fun `create rejects combination without resolvable provider`() {
        val request =
            CreateTestRunRequest(
                combinations = listOf(CombinationRequest(methodType = "CARD", country = "BR", currency = "BRL")),
            )

        assertThatThrownBy { service.createTestRun("acc-1", request) }
            .isInstanceOf(ValidationException::class.java)
            .hasMessageContaining("provider")
    }

    @Test
    fun `create rejects duplicated combinations with detail`() {
        val request =
            CreateTestRunRequest(
                provider = "stripe",
                combinations =
                    listOf(
                        CombinationRequest(methodType = "CARD", country = "BR", currency = "BRL"),
                        CombinationRequest(methodType = "CARD", country = "BR", currency = "BRL"),
                    ),
            )

        assertThatThrownBy { service.createTestRun("acc-1", request) }
            .isInstanceOf(ValidationException::class.java)
            .hasMessageContaining("Duplicated combination")
    }

    private fun runWithCombination(): Pair<TestRun, TestCombination> {
        val run = TestRun(accountCode = "acc-1", globalProvider = "stripe", status = TestRunStatus.RECEIVED)
        val combination =
            TestCombination(
                testRunId = run.id,
                position = 0,
                methodType = "CARD",
                country = "BR",
                currency = "BRL",
                provider = "stripe",
            )
        every { testRunRepository.findById(run.id) } returns Optional.of(run)
        every { combinationRepository.findByTestRunIdOrderByPosition(run.id) } returns listOf(combination)
        return run to combination
    }

    @Test
    fun `happy path completes combination with evidence and comparison`() {
        val (run, combination) = runWithCombination()
        val stagingRequest = objectMapper.readTree("""{"amount":{"value":1,"currency":"BRL"}}""")
        val comparison = objectMapper.readTree("""{"verdict":"MATCH"}""")
        every { replaySearchService.findProductionPayment(any(), any()) } returns evidence
        every { requestBuilderService.build("acc-1", any(), evidence.request) } returns stagingRequest
        every { stagingExecutionService.execute(stagingRequest) } returns
            StagingEvidence(
                request = stagingRequest,
                publicApiResponse = objectMapper.readTree("""{"status":"SUCCEEDED"}"""),
                gatewayResponse = objectMapper.readTree("""{"status":"SUCCEEDED"}"""),
                traceId = "stg-trace",
            )
        every { comparisonService.compare(evidence.gatewayResponse, any()) } returns comparison

        service.processRun(run.id)

        assertThat(run.status).isEqualTo(TestRunStatus.COMPLETED)
        assertThat(run.completedAt).isNotNull
        assertThat(combination.status).isEqualTo(CombinationStatus.COMPLETED)
        assertThat(combination.prodPaymentId).isEqualTo("prod-1")
        assertThat(combination.matchQuality).isEqualTo(MatchQuality.EXACT)
        assertThat(combination.stagingTraceId).isEqualTo("stg-trace")
        assertThat(combination.comparison).isEqualTo(comparison)
    }

    @Test
    fun `no production match marks combination as no match without staging execution`() {
        val (run, combination) = runWithCombination()
        every { replaySearchService.findProductionPayment(any(), any()) } returns null

        service.processRun(run.id)

        assertThat(combination.status).isEqualTo(CombinationStatus.NO_MATCH)
        assertThat(combination.failureReason).contains("7 days")
        assertThat(run.status).isEqualTo(TestRunStatus.COMPLETED)
    }

    @Test
    fun `preparation failure records stage and reason`() {
        val (run, combination) = runWithCombination()
        every { replaySearchService.findProductionPayment(any(), any()) } returns evidence
        every { requestBuilderService.build(any(), any(), any()) } throws
            PreparationException("No test payment method configured for CARD")

        service.processRun(run.id)

        assertThat(combination.status).isEqualTo(CombinationStatus.FAILED)
        assertThat(combination.failureStage).isEqualTo(FailureStage.PREPARATION)
        assertThat(combination.failureReason).contains("No test payment method")
    }

    @Test
    fun `execution failure records stage and keeps production evidence`() {
        val (run, combination) = runWithCombination()
        val stagingRequest = objectMapper.readTree("{}")
        every { replaySearchService.findProductionPayment(any(), any()) } returns evidence
        every { requestBuilderService.build(any(), any(), any()) } returns stagingRequest
        every { stagingExecutionService.execute(any()) } throws ExecutionException("staging timeout")

        service.processRun(run.id)

        assertThat(combination.status).isEqualTo(CombinationStatus.FAILED)
        assertThat(combination.failureStage).isEqualTo(FailureStage.EXECUTION)
        assertThat(combination.prodPaymentId).isEqualTo("prod-1")
        assertThat(run.status).isEqualTo(TestRunStatus.COMPLETED)
    }

    @Test
    fun `get test run of another account is not found`() {
        val runId = UUID.randomUUID()
        every { testRunRepository.findByIdAndAccountCode(runId, "acc-1") } returns null

        assertThatThrownBy { service.getTestRun("acc-1", runId) }
            .isInstanceOf(NotFoundException::class.java)
    }

    @Test
    fun `used payment ids are excluded for following combinations`() {
        val run = TestRun(accountCode = "acc-1", globalProvider = "stripe")
        val first =
            TestCombination(testRunId = run.id, position = 0, methodType = "CARD", country = "BR", currency = "BRL", provider = "stripe")
        val second =
            TestCombination(testRunId = run.id, position = 1, methodType = "CARD", country = "CO", currency = "COP", provider = "stripe")
        every { testRunRepository.findById(run.id) } returns Optional.of(run)
        every { combinationRepository.findByTestRunIdOrderByPosition(run.id) } returns listOf(first, second)
        val excludedSnapshots = mutableListOf<Set<String>>()
        every { replaySearchService.findProductionPayment(any(), any()) } answers {
            excludedSnapshots.add(HashSet(secondArg<Set<String>>()))
            if (excludedSnapshots.size == 1) evidence else null
        }

        service.processRun(run.id)

        assertThat(excludedSnapshots.first()).isEmpty()
        assertThat(excludedSnapshots.last()).containsExactly("prod-1")
    }
}
