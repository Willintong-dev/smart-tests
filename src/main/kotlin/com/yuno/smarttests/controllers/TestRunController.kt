package com.yuno.smarttests.controllers

import com.yuno.smarttests.domains.requests.CreateTestRunRequest
import com.yuno.smarttests.domains.responses.CreateTestRunResponse
import com.yuno.smarttests.domains.responses.TestRunHistoryEntry
import com.yuno.smarttests.domains.responses.TestRunResponse
import com.yuno.smarttests.domains.responses.toHistoryEntry
import com.yuno.smarttests.domains.responses.toTestRunResponse
import com.yuno.smarttests.services.TestRunService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/v1/test-runs")
class TestRunController(
    private val testRunService: TestRunService,
) {
    @PostMapping
    fun create(
        @RequestHeader("X-Account-Code") accountCode: String,
        @Valid @RequestBody request: CreateTestRunRequest,
    ): ResponseEntity<CreateTestRunResponse> {
        val run = testRunService.createTestRun(accountCode, request)
        testRunService.processRun(run.id)
        return ResponseEntity
            .status(HttpStatus.ACCEPTED)
            .body(CreateTestRunResponse(testRunId = run.id, status = run.status.name))
    }

    @GetMapping("/{testRunId}")
    fun get(
        @RequestHeader("X-Account-Code") accountCode: String,
        @PathVariable testRunId: UUID,
    ): TestRunResponse {
        val (run, combinations) = testRunService.getTestRun(accountCode, testRunId)
        return toTestRunResponse(run, combinations)
    }

    @GetMapping
    fun history(
        @RequestHeader("X-Account-Code") accountCode: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
    ): List<TestRunHistoryEntry> =
        testRunService
            .history(accountCode, page, size.coerceAtMost(100))
            .content
            .map { run -> toHistoryEntry(run, testRunService.combinationsFor(run.id)) }
}
