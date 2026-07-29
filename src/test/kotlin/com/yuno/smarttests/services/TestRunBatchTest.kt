package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.ObjectMapper
import com.yuno.smarttests.domains.CombinationStatus
import com.yuno.smarttests.domains.FailureStage
import com.yuno.smarttests.domains.MatchQuality
import com.yuno.smarttests.domains.TestCombination
import com.yuno.smarttests.domains.TestRun
import com.yuno.smarttests.domains.TestRunStatus
import com.yuno.smarttests.domains.exceptions.ExecutionException
import com.yuno.smarttests.repositories.TestCombinationRepository
import com.yuno.smarttests.repositories.TestRunRepository
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.Optional
import java.util.concurrent.atomic.AtomicInteger

class TestRunBatchTest {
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

    private val run = TestRun(accountCode = "acc-1", globalProvider = "stripe")
    private val stagingRequest = objectMapper.readTree("""{"amount":{"value":1,"currency":"BRL"}}""")

    private fun combination(position: Int): TestCombination =
        TestCombination(
            testRunId = run.id,
            position = position,
            methodType = "CARD",
            country = "BR",
            currency = listOf("BRL", "COP", "MXN", "USD", "ARS")[position],
            provider = "stripe",
        )

    private fun evidence(paymentId: String): ProductionEvidence =
        ProductionEvidence(
            paymentId = paymentId,
            traceId = "trace-$paymentId",
            request = objectMapper.readTree("""{"description":"prod"}"""),
            gatewayResponse = objectMapper.readTree("""{"status":"SUCCEEDED"}"""),
            matchQuality = MatchQuality.EXACT,
        )

    @BeforeEach
    fun setUp() {
        every { testRunRepository.save(any()) } answers { firstArg() }
        every { combinationRepository.save(any()) } answers { firstArg() }
        every { testRunRepository.findById(run.id) } returns Optional.of(run)
        every { requestBuilderService.build(any(), any(), any()) } returns stagingRequest
        every { stagingExecutionService.execute(any()) } returns
            StagingEvidence(
                request = stagingRequest,
                publicApiResponse = objectMapper.readTree("""{"status":"SUCCEEDED"}"""),
                gatewayResponse = objectMapper.readTree("""{"status":"SUCCEEDED"}"""),
                traceId = "stg-trace",
            )
        every { comparisonService.compare(any(), any()) } returns objectMapper.readTree("""{"verdict":"MATCH"}""")
    }

    @Test
    fun `five combinations use five distinct production payments`() {
        val combinations = (0..4).map(::combination)
        every { combinationRepository.findByTestRunIdOrderByPosition(run.id) } returns combinations
        val counter = AtomicInteger()
        every { replaySearchService.findProductionPayment(any(), any()) } answers {
            val excluded = secondArg<Set<String>>()
            generateSequence(counter.incrementAndGet()) { it + 1 }
                .map { "prod-$it" }
                .first { it !in excluded }
                .let(::evidence)
        }

        service.processRun(run.id)

        val usedPayments = combinations.map { it.prodPaymentId }
        assertThat(usedPayments).doesNotContainNull()
        assertThat(usedPayments).doesNotHaveDuplicates()
        assertThat(combinations).allMatch { it.status == CombinationStatus.COMPLETED }
    }

    @Test
    fun `a failing combination does not block the rest of the batch`() {
        val combinations = (0..2).map(::combination)
        every { combinationRepository.findByTestRunIdOrderByPosition(run.id) } returns combinations
        val calls = AtomicInteger()
        every { replaySearchService.findProductionPayment(any(), any()) } answers { evidence("prod-${calls.incrementAndGet()}") }
        every { stagingExecutionService.execute(any()) } throws ExecutionException("staging down") andThenMany
            listOf(
                StagingEvidence(stagingRequest, objectMapper.readTree("""{"status":"SUCCEEDED"}"""), null, null),
                StagingEvidence(stagingRequest, objectMapper.readTree("""{"status":"SUCCEEDED"}"""), null, null),
            )

        service.processRun(run.id)

        assertThat(combinations[0].status).isEqualTo(CombinationStatus.FAILED)
        assertThat(combinations[0].failureStage).isEqualTo(FailureStage.EXECUTION)
        assertThat(combinations[1].status).isEqualTo(CombinationStatus.COMPLETED)
        assertThat(combinations[2].status).isEqualTo(CombinationStatus.COMPLETED)
        assertThat(run.status).isEqualTo(TestRunStatus.COMPLETED)
    }

    @Test
    fun `combinations without match report no match while others complete`() {
        val combinations = (0..1).map(::combination)
        every { combinationRepository.findByTestRunIdOrderByPosition(run.id) } returns combinations
        every { replaySearchService.findProductionPayment(any(), any()) } answers { evidence("prod-1") } andThenAnswer { null }

        service.processRun(run.id)

        assertThat(combinations[0].status).isEqualTo(CombinationStatus.COMPLETED)
        assertThat(combinations[1].status).isEqualTo(CombinationStatus.NO_MATCH)
    }
}
