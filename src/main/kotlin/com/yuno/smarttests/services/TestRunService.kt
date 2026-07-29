package com.yuno.smarttests.services

import com.yuno.smarttests.domains.CombinationStatus
import com.yuno.smarttests.domains.FailureStage
import com.yuno.smarttests.domains.SearchCriteria
import com.yuno.smarttests.domains.TestCombination
import com.yuno.smarttests.domains.TestRun
import com.yuno.smarttests.domains.TestRunStatus
import com.yuno.smarttests.domains.exceptions.ExecutionException
import com.yuno.smarttests.domains.exceptions.NotFoundException
import com.yuno.smarttests.domains.exceptions.PreparationException
import com.yuno.smarttests.domains.exceptions.SearchException
import com.yuno.smarttests.domains.exceptions.ValidationException
import com.yuno.smarttests.domains.requests.CreateTestRunRequest
import com.yuno.smarttests.repositories.TestCombinationRepository
import com.yuno.smarttests.repositories.TestRunRepository
import org.slf4j.LoggerFactory
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Service
import java.time.OffsetDateTime
import java.util.UUID

@Service
class TestRunService(
    private val testRunRepository: TestRunRepository,
    private val combinationRepository: TestCombinationRepository,
    private val replaySearchService: ReplaySearchService,
    private val requestBuilderService: RequestBuilderService,
    private val stagingExecutionService: StagingExecutionService,
    private val comparisonService: ComparisonService,
    private val productionEvidenceRedactor: ProductionEvidenceRedactor,
) {
    private val logger = LoggerFactory.getLogger(TestRunService::class.java)

    fun createTestRun(
        accountCode: String,
        request: CreateTestRunRequest,
    ): TestRun {
        val effectiveProviders = validate(request)
        val run = testRunRepository.save(TestRun(accountCode = accountCode, globalProvider = request.provider))
        request.combinations.forEachIndexed { index, combination ->
            combinationRepository.save(
                TestCombination(
                    testRunId = run.id,
                    position = index,
                    methodType = combination.methodType,
                    country = combination.country,
                    currency = combination.currency,
                    provider = effectiveProviders[index],
                ),
            )
        }
        return run
    }

    @Async("replayExecutor")
    fun processRun(runId: UUID) {
        val run = testRunRepository.findById(runId).orElse(null) ?: return
        run.status = TestRunStatus.RUNNING
        testRunRepository.save(run)
        val usedPaymentIds = mutableSetOf<String>()
        combinationRepository.findByTestRunIdOrderByPosition(runId).forEach { combination ->
            processCombination(run.accountCode, combination, usedPaymentIds)
        }
        run.status = TestRunStatus.COMPLETED
        run.completedAt = OffsetDateTime.now()
        testRunRepository.save(run)
    }

    fun getTestRun(
        accountCode: String,
        runId: UUID,
    ): Pair<TestRun, List<TestCombination>> {
        val run =
            testRunRepository.findByIdAndAccountCode(runId, accountCode)
                ?: throw NotFoundException("Test run $runId not found")
        return run to combinationRepository.findByTestRunIdOrderByPosition(run.id)
    }

    fun history(
        accountCode: String,
        page: Int,
        size: Int,
    ): Page<TestRun> = testRunRepository.findByAccountCodeOrderByRequestedAtDesc(accountCode, PageRequest.of(page, size))

    fun combinationsFor(runId: UUID): List<TestCombination> = combinationRepository.findByTestRunIdOrderByPosition(runId)

    private fun validate(request: CreateTestRunRequest): List<String> {
        if (request.combinations.isEmpty()) {
            throw ValidationException("At least one combination is required")
        }
        val effectiveProviders =
            request.combinations.mapIndexed { index, combination ->
                combination.provider ?: request.provider
                    ?: throw ValidationException(
                        "No provider for combination",
                        listOf("combinations[$index]"),
                    )
            }
        val duplicates =
            request.combinations
                .mapIndexed { index, combination ->
                    index to "${combination.methodType}/${combination.country}/${combination.currency}/${effectiveProviders[index]}"
                }.groupBy({ it.second }, { it.first })
                .filterValues { it.size > 1 }
        if (duplicates.isNotEmpty()) {
            throw ValidationException(
                "Duplicated combination ${duplicates.keys.first()}",
                duplicates.values
                    .flatten()
                    .drop(1)
                    .map { "combinations[$it]" },
            )
        }
        return effectiveProviders
    }

    private fun processCombination(
        accountCode: String,
        combination: TestCombination,
        usedPaymentIds: MutableSet<String>,
    ) {
        val criteria =
            SearchCriteria(
                methodType = combination.methodType,
                country = combination.country,
                currency = combination.currency,
                provider = combination.provider,
            )
        try {
            transition(combination, CombinationStatus.SEARCHING)
            val evidence = replaySearchService.findProductionPayment(criteria, usedPaymentIds)
            if (evidence == null) {
                combination.failureReason = "No production payment found within the last 7 days"
                transition(combination, CombinationStatus.NO_MATCH)
                return
            }
            usedPaymentIds.add(evidence.paymentId)
            combination.prodPaymentId = evidence.paymentId
            combination.prodTraceId = evidence.traceId
            combination.prodRequest = productionEvidenceRedactor.redact(evidence.request)
            combination.prodGatewayResponse = productionEvidenceRedactor.redact(evidence.gatewayResponse)
            combination.matchQuality = evidence.matchQuality
            transition(combination, CombinationStatus.PREPARING)
            val stagingRequest = requestBuilderService.build(accountCode, criteria, evidence.request)
            combination.stagingRequest = stagingRequest
            transition(combination, CombinationStatus.EXECUTING)
            val stagingEvidence = stagingExecutionService.execute(stagingRequest)
            combination.stagingPublicApiResponse = stagingEvidence.publicApiResponse
            combination.stagingGatewayResponse = stagingEvidence.gatewayResponse
            combination.stagingTraceId = stagingEvidence.traceId
            combination.comparison = comparisonService.compare(evidence.gatewayResponse, stagingEvidence.gatewayResponse)
            transition(combination, CombinationStatus.COMPLETED)
        } catch (exception: SearchException) {
            fail(combination, FailureStage.SEARCH, exception.message)
        } catch (exception: PreparationException) {
            fail(combination, FailureStage.PREPARATION, exception.message)
        } catch (exception: ExecutionException) {
            fail(combination, FailureStage.EXECUTION, exception.message)
        } catch (exception: Exception) {
            logger.error("Unexpected failure processing combination ${combination.id}", exception)
            fail(combination, currentStage(combination), exception.message)
        }
    }

    private fun currentStage(combination: TestCombination): FailureStage =
        when (combination.status) {
            CombinationStatus.SEARCHING -> FailureStage.SEARCH
            CombinationStatus.PREPARING -> FailureStage.PREPARATION
            else -> FailureStage.EXECUTION
        }

    private fun fail(
        combination: TestCombination,
        stage: FailureStage,
        reason: String?,
    ) {
        combination.failureStage = stage
        combination.failureReason = reason ?: "Unknown error"
        transition(combination, CombinationStatus.FAILED)
    }

    private fun transition(
        combination: TestCombination,
        status: CombinationStatus,
    ) {
        combination.status = status
        combination.updatedAt = OffsetDateTime.now()
        combinationRepository.save(combination)
    }
}
