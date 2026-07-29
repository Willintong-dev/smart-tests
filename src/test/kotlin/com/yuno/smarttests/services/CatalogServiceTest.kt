package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.ObjectMapper
import com.yuno.smarttests.domains.TestPaymentMethod
import com.yuno.smarttests.domains.exceptions.ConflictException
import com.yuno.smarttests.domains.exceptions.NotFoundException
import com.yuno.smarttests.domains.requests.PaymentMethodRequest
import com.yuno.smarttests.repositories.TestPaymentMethodRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.UUID

class CatalogServiceTest {
    private val objectMapper = ObjectMapper()
    private val repository = mockk<TestPaymentMethodRepository>()
    private val service = CatalogService(repository)
    private val instrument = objectMapper.readTree("""{"card":{"number":"4111111111111111"}}""")
    private val request = PaymentMethodRequest(methodType = "CARD", country = "BR", currency = "BRL", instrumentData = instrument)

    @BeforeEach
    fun setUp() {
        every { repository.save(any()) } answers { firstArg() }
    }

    @Test
    fun `creates entry scoped to the account`() {
        every { repository.findByAccountCodeAndMethodType("acc-1", "CARD") } returns emptyList()

        val created = service.create("acc-1", request)

        assertThat(created.accountCode).isEqualTo("acc-1")
        assertThat(created.methodType).isEqualTo("CARD")
        assertThat(created.instrumentData).isEqualTo(instrument)
    }

    @Test
    fun `rejects duplicated applicability for the same account`() {
        every { repository.findByAccountCodeAndMethodType("acc-1", "CARD") } returns
            listOf(
                TestPaymentMethod(
                    accountCode = "acc-1",
                    methodType = "CARD",
                    country = "BR",
                    currency = "BRL",
                    instrumentData = instrument,
                ),
            )

        assertThatThrownBy { service.create("acc-1", request) }
            .isInstanceOf(ConflictException::class.java)
            .hasMessageContaining("already exists")
    }

    @Test
    fun `update replaces data and refreshes updated at`() {
        val existing =
            TestPaymentMethod(accountCode = "acc-1", methodType = "CARD", country = "BR", currency = "BRL", instrumentData = instrument)
        every { repository.findByIdAndAccountCode(existing.id, "acc-1") } returns existing
        every { repository.findByAccountCodeAndMethodType("acc-1", "CARD") } returns listOf(existing)
        val before = existing.updatedAt
        val newInstrument = objectMapper.readTree("""{"card":{"number":"4242424242424242"}}""")

        val updated =
            service.update(
                "acc-1",
                existing.id,
                PaymentMethodRequest(methodType = "CARD", country = "BR", currency = "BRL", instrumentData = newInstrument),
            )

        assertThat(updated.instrumentData).isEqualTo(newInstrument)
        assertThat(updated.updatedAt).isAfterOrEqualTo(before)
    }

    @Test
    fun `update of an entry from another account is not found`() {
        val id = UUID.randomUUID()
        every { repository.findByIdAndAccountCode(id, "acc-1") } returns null

        assertThatThrownBy { service.update("acc-1", id, request) }
            .isInstanceOf(NotFoundException::class.java)
    }

    @Test
    fun `delete removes own entry and rejects foreign one`() {
        val existing = TestPaymentMethod(accountCode = "acc-1", methodType = "CARD", instrumentData = instrument)
        every { repository.findByIdAndAccountCode(existing.id, "acc-1") } returns existing
        every { repository.delete(existing) } returns Unit

        service.delete("acc-1", existing.id)

        verify { repository.delete(existing) }
        every { repository.findByIdAndAccountCode(existing.id, "acc-2") } returns null
        assertThatThrownBy { service.delete("acc-2", existing.id) }
            .isInstanceOf(NotFoundException::class.java)
    }
}
