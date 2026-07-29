package com.yuno.smarttests.services

import com.yuno.smarttests.domains.TestCombination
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

class TestRunValidationTest {
    private val testRunRepository = mockk<TestRunRepository>()
    private val combinationRepository = mockk<TestCombinationRepository>()
    private val service =
        TestRunService(
            testRunRepository,
            combinationRepository,
            mockk(),
            mockk(),
            mockk(),
            mockk(),
            ProductionEvidenceRedactor(),
        )
    private val savedCombinations = mutableListOf<TestCombination>()

    @BeforeEach
    fun setUp() {
        savedCombinations.clear()
        every { testRunRepository.save(any()) } answers { firstArg() }
        every { combinationRepository.save(capture(savedCombinations)) } answers { firstArg() }
    }

    @Test
    fun `per combination provider prevails over the global one`() {
        val request =
            CreateTestRunRequest(
                provider = "stripe",
                combinations =
                    listOf(
                        CombinationRequest(methodType = "CARD", country = "BR", currency = "BRL", provider = "adyen"),
                        CombinationRequest(methodType = "PIX", country = "BR", currency = "BRL"),
                    ),
            )

        service.createTestRun("acc-1", request)

        assertThat(savedCombinations.map { it.provider }).containsExactly("adyen", "stripe")
    }

    @Test
    fun `same combination with different provider is not a duplicate`() {
        val request =
            CreateTestRunRequest(
                combinations =
                    listOf(
                        CombinationRequest(methodType = "CARD", country = "BR", currency = "BRL", provider = "stripe"),
                        CombinationRequest(methodType = "CARD", country = "BR", currency = "BRL", provider = "adyen"),
                    ),
            )

        service.createTestRun("acc-1", request)

        assertThat(savedCombinations).hasSize(2)
    }

    @Test
    fun `duplicate resolved through global provider is rejected with positions`() {
        val request =
            CreateTestRunRequest(
                provider = "stripe",
                combinations =
                    listOf(
                        CombinationRequest(methodType = "CARD", country = "BR", currency = "BRL"),
                        CombinationRequest(methodType = "PIX", country = "BR", currency = "BRL"),
                        CombinationRequest(methodType = "CARD", country = "BR", currency = "BRL", provider = "stripe"),
                    ),
            )

        assertThatThrownBy { service.createTestRun("acc-1", request) }
            .isInstanceOf(ValidationException::class.java)
            .hasMessageContaining("CARD/BR/BRL/stripe")
            .extracting { (it as ValidationException).details }
            .isEqualTo(listOf("combinations[2]"))
    }

    @Test
    fun `combination without any provider identifies its position`() {
        val request =
            CreateTestRunRequest(
                combinations =
                    listOf(
                        CombinationRequest(methodType = "CARD", country = "BR", currency = "BRL", provider = "stripe"),
                        CombinationRequest(methodType = "PIX", country = "BR", currency = "BRL"),
                    ),
            )

        assertThatThrownBy { service.createTestRun("acc-1", request) }
            .isInstanceOf(ValidationException::class.java)
            .extracting { (it as ValidationException).details }
            .isEqualTo(listOf("combinations[1]"))
    }
}
