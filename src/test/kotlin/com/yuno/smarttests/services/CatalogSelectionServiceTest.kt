package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.ObjectMapper
import com.yuno.smarttests.domains.TestPaymentMethod
import com.yuno.smarttests.domains.exceptions.PreparationException
import com.yuno.smarttests.repositories.TestPaymentMethodRepository
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime

class CatalogSelectionServiceTest {
    private val objectMapper = ObjectMapper()
    private val repository = mockk<TestPaymentMethodRepository>()
    private val service = CatalogSelectionService(repository)
    private val baseTime = OffsetDateTime.parse("2026-07-28T10:00:00Z")

    private fun entry(
        country: String? = null,
        currency: String? = null,
        updatedMinutesAgo: Long = 0,
        label: String,
    ): TestPaymentMethod =
        TestPaymentMethod(
            accountCode = "acc-1",
            methodType = "CARD",
            country = country,
            currency = currency,
            instrumentData = objectMapper.readTree("""{"label":"$label"}"""),
            updatedAt = baseTime.minusMinutes(updatedMinutesAgo),
        )

    @Test
    fun `prefers the most specific entry for the combination`() {
        every { repository.findByAccountCodeAndMethodType("acc-1", "CARD") } returns
            listOf(
                entry(label = "generic"),
                entry(currency = "BRL", label = "currency-only"),
                entry(country = "BR", label = "country-only"),
                entry(country = "BR", currency = "BRL", label = "full"),
            )

        val selected = service.select("acc-1", "CARD", "BR", "BRL")

        assertThat(selected.instrumentData["label"].asText()).isEqualTo("full")
    }

    @Test
    fun `country beats currency in specificity`() {
        every { repository.findByAccountCodeAndMethodType("acc-1", "CARD") } returns
            listOf(entry(currency = "BRL", label = "currency-only"), entry(country = "BR", label = "country-only"))

        val selected = service.select("acc-1", "CARD", "BR", "BRL")

        assertThat(selected.instrumentData["label"].asText()).isEqualTo("country-only")
    }

    @Test
    fun `entries for another country are not applicable`() {
        every { repository.findByAccountCodeAndMethodType("acc-1", "CARD") } returns
            listOf(entry(country = "CO", label = "colombia"), entry(label = "generic"))

        val selected = service.select("acc-1", "CARD", "BR", "BRL")

        assertThat(selected.instrumentData["label"].asText()).isEqualTo("generic")
    }

    @Test
    fun `same specificity resolves deterministically by most recent update`() {
        every { repository.findByAccountCodeAndMethodType("acc-1", "CARD") } returns
            listOf(
                entry(country = "BR", updatedMinutesAgo = 60, label = "older"),
                entry(country = "BR", updatedMinutesAgo = 5, label = "newer"),
            )

        val selected = service.select("acc-1", "CARD", "BR", "BRL")

        assertThat(selected.instrumentData["label"].asText()).isEqualTo("newer")
    }

    @Test
    fun `missing configuration fails preparation with actionable message`() {
        every { repository.findByAccountCodeAndMethodType("acc-1", "PIX") } returns emptyList()

        assertThatThrownBy { service.select("acc-1", "PIX", "BR", "BRL") }
            .isInstanceOf(PreparationException::class.java)
            .hasMessageContaining("PIX")
    }
}
