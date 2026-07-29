package com.yuno.smarttests.repositories

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import com.yuno.smarttests.domains.CombinationStatus
import com.yuno.smarttests.domains.TestCombination
import com.yuno.smarttests.domains.TestPaymentMethod
import com.yuno.smarttests.domains.TestRun
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.dao.DataIntegrityViolationException
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class RepositoriesIT {
    companion object {
        @Container
        @ServiceConnection
        @JvmStatic
        val postgres = PostgreSQLContainer("postgres:16-alpine")
    }

    @Autowired
    lateinit var paymentMethodRepository: TestPaymentMethodRepository

    @Autowired
    lateinit var testRunRepository: TestRunRepository

    @Autowired
    lateinit var combinationRepository: TestCombinationRepository

    private val objectMapper = ObjectMapper().registerKotlinModule()

    @Test
    fun `persists and reloads payment method with jsonb instrument data`() {
        val instrument = objectMapper.readTree("""{"number":"4111111111111111","holder_name":"Test User"}""")
        val saved =
            paymentMethodRepository.saveAndFlush(
                TestPaymentMethod(accountCode = "acc-1", methodType = "CARD", country = "BR", instrumentData = instrument),
            )

        val reloaded = paymentMethodRepository.findByIdAndAccountCode(saved.id, "acc-1")

        assertThat(reloaded).isNotNull
        assertThat(reloaded!!.instrumentData["number"].asText()).isEqualTo("4111111111111111")
        assertThat(reloaded.country).isEqualTo("BR")
    }

    @Test
    fun `rejects duplicated generic entries with null country and currency`() {
        val instrument = objectMapper.readTree("""{"number":"4111111111111111"}""")
        paymentMethodRepository.saveAndFlush(
            TestPaymentMethod(accountCode = "acc-2", methodType = "CARD", instrumentData = instrument),
        )

        assertThatThrownBy {
            paymentMethodRepository.saveAndFlush(
                TestPaymentMethod(accountCode = "acc-2", methodType = "CARD", instrumentData = instrument),
            )
        }.isInstanceOf(DataIntegrityViolationException::class.java)
    }

    @Test
    fun `persists run with combinations and reloads them ordered by position`() {
        val run = testRunRepository.saveAndFlush(TestRun(accountCode = "acc-3", globalProvider = "stripe"))
        val evidence = objectMapper.readTree("""{"status":"SUCCEEDED"}""")
        combinationRepository.saveAndFlush(
            TestCombination(
                testRunId = run.id,
                position = 1,
                methodType = "PIX",
                country = "BR",
                currency = "BRL",
                provider = "ebanx",
            ),
        )
        combinationRepository.saveAndFlush(
            TestCombination(
                testRunId = run.id,
                position = 0,
                methodType = "CARD",
                country = "BR",
                currency = "BRL",
                provider = "stripe",
                status = CombinationStatus.COMPLETED,
                prodGatewayResponse = evidence,
            ),
        )

        val combinations = combinationRepository.findByTestRunIdOrderByPosition(run.id)

        assertThat(combinations).hasSize(2)
        assertThat(combinations[0].methodType).isEqualTo("CARD")
        assertThat(combinations[0].prodGatewayResponse!!["status"].asText()).isEqualTo("SUCCEEDED")
        assertThat(combinations[1].methodType).isEqualTo("PIX")
    }

    @Test
    fun `history pages runs by account in descending request order`() {
        val older =
            TestRun(
                accountCode = "acc-history",
                requestedAt =
                    java.time.OffsetDateTime
                        .now()
                        .minusHours(2),
            )
        val newer = TestRun(accountCode = "acc-history", requestedAt = java.time.OffsetDateTime.now())
        testRunRepository.saveAndFlush(older)
        testRunRepository.saveAndFlush(newer)
        testRunRepository.saveAndFlush(TestRun(accountCode = "another-account"))

        val page =
            testRunRepository.findByAccountCodeOrderByRequestedAtDesc(
                "acc-history",
                org.springframework.data.domain.PageRequest
                    .of(0, 10),
            )

        assertThat(page.content).hasSize(2)
        assertThat(page.content[0].id).isEqualTo(newer.id)
        assertThat(page.content[1].id).isEqualTo(older.id)
    }

    @Test
    fun `run lookup is isolated by account`() {
        val run = testRunRepository.saveAndFlush(TestRun(accountCode = "acc-4"))

        assertThat(testRunRepository.findByIdAndAccountCode(run.id, "other-account")).isNull()
        assertThat(testRunRepository.findByIdAndAccountCode(run.id, "acc-4")).isNotNull
    }
}
