package com.yuno.smarttests.controllers

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.PropertyNamingStrategies
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import com.yuno.smarttests.domains.TestCombination
import com.yuno.smarttests.domains.TestRun
import com.yuno.smarttests.domains.exceptions.NotFoundException
import com.yuno.smarttests.domains.exceptions.ValidationException
import com.yuno.smarttests.services.TestRunService
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.http.MediaType
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.util.UUID

class TestRunControllerTest {
    private val service = mockk<TestRunService>()
    private val objectMapper =
        ObjectMapper()
            .registerKotlinModule()
            .registerModule(JavaTimeModule())
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
    private val mockMvc =
        MockMvcBuilders
            .standaloneSetup(TestRunController(service))
            .setControllerAdvice(GlobalExceptionHandler())
            .setMessageConverters(MappingJackson2HttpMessageConverter(objectMapper))
            .build()

    private val validBody =
        """
        {"provider":"stripe","combinations":[{"method_type":"CARD","country":"BR","currency":"BRL"}]}
        """.trimIndent()

    @Test
    fun `create accepts run and returns 202 with id`() {
        val run = TestRun(accountCode = "acc-1", globalProvider = "stripe")
        every { service.createTestRun("acc-1", any()) } returns run
        every { service.processRun(run.id) } just Runs

        mockMvc
            .perform(
                post("/v1/test-runs")
                    .header("X-Account-Code", "acc-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(validBody),
            ).andExpect(status().isAccepted)
            .andExpect(jsonPath("$.test_run_id").value(run.id.toString()))
            .andExpect(jsonPath("$.status").value("RECEIVED"))

        verify { service.processRun(run.id) }
    }

    @Test
    fun `create without account header is 400`() {
        mockMvc
            .perform(post("/v1/test-runs").contentType(MediaType.APPLICATION_JSON).content(validBody))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
    }

    @Test
    fun `create with empty combinations is 400`() {
        mockMvc
            .perform(
                post("/v1/test-runs")
                    .header("X-Account-Code", "acc-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"provider":"stripe","combinations":[]}"""),
            ).andExpect(status().isBadRequest)
    }

    @Test
    fun `create with duplicated combinations is 400 with detail`() {
        every { service.createTestRun("acc-1", any()) } throws
            ValidationException("Duplicated combination CARD/BR/BRL/stripe", listOf("combinations[1]"))

        mockMvc
            .perform(
                post("/v1/test-runs")
                    .header("X-Account-Code", "acc-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(validBody),
            ).andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.message").value("Duplicated combination CARD/BR/BRL/stripe"))
            .andExpect(jsonPath("$.details[0]").value("combinations[1]"))
    }

    @Test
    fun `get returns full report`() {
        val run = TestRun(accountCode = "acc-1")
        val combination =
            TestCombination(
                testRunId = run.id,
                position = 0,
                methodType = "CARD",
                country = "BR",
                currency = "BRL",
                provider = "stripe",
            )
        every { service.getTestRun("acc-1", run.id) } returns (run to listOf(combination))

        mockMvc
            .perform(get("/v1/test-runs/${run.id}").header("X-Account-Code", "acc-1"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.test_run_id").value(run.id.toString()))
            .andExpect(jsonPath("$.summary.total").value(1))
            .andExpect(jsonPath("$.results[0].search_criteria.method_type").value("CARD"))

        verify { service.getTestRun("acc-1", run.id) }
    }

    @Test
    fun `get of unknown or foreign run is 404`() {
        val runId = UUID.randomUUID()
        every { service.getTestRun("acc-1", runId) } throws NotFoundException("Test run $runId not found")

        mockMvc
            .perform(get("/v1/test-runs/$runId").header("X-Account-Code", "acc-1"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.error").value("NOT_FOUND"))
    }

    @Test
    fun `history lists account runs`() {
        val run = TestRun(accountCode = "acc-1")
        every { service.history("acc-1", 0, 20) } returns PageImpl(listOf(run))
        every { service.combinationsFor(run.id) } returns emptyList()

        mockMvc
            .perform(get("/v1/test-runs").header("X-Account-Code", "acc-1"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].test_run_id").value(run.id.toString()))
    }
}
