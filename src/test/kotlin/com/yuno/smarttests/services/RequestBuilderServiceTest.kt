package com.yuno.smarttests.services

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import com.yuno.smarttests.clients.StagingCustomerClient
import com.yuno.smarttests.domains.SearchCriteria
import com.yuno.smarttests.domains.TestPaymentMethod
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class RequestBuilderServiceTest {
    private val objectMapper = ObjectMapper().registerKotlinModule()
    private val catalogSelectionService = mockk<CatalogSelectionService>()
    private val stagingCustomerClient = mockk<StagingCustomerClient>()
    private val service =
        RequestBuilderService(
            sanitizer = PaymentBodySanitizer(objectMapper),
            catalogSelectionService = catalogSelectionService,
            stagingCustomerClient = stagingCustomerClient,
            objectMapper = objectMapper,
        )
    private val criteria = SearchCriteria(methodType = "CARD", country = "BR", currency = "BRL", provider = "stripe")
    private val catalogEntry =
        TestPaymentMethod(
            accountCode = "acc-1",
            methodType = "CARD",
            instrumentData = objectMapper.readTree("""{"number":"4111111111111111","holder_name":"Test User"}"""),
        )

    @Test
    fun `injects catalog instrument as direct card data never from production`() {
        every { catalogSelectionService.select("acc-1", "CARD", "BR", "BRL") } returns catalogEntry
        val prodRequest =
            objectMapper.readTree(
                """{"payment_method":{"type":"CARD","detail":{"card":{"number":"5555555555554444"}}},"description":"x"}""",
            )

        val request = service.build("acc-1", criteria, prodRequest)

        assertThat(request["payment_method"]["type"].asText()).isEqualTo("CARD")
        assertThat(
            request["payment_method"]["detail"]["card"]["card_data"]["number"].asText(),
        ).isEqualTo("4111111111111111")
        assertThat(request.toString()).doesNotContain("5555555555554444")
    }

    @Test
    fun `targets the staging account and direct workflow`() {
        every { catalogSelectionService.select("acc-1", "CARD", "BR", "BRL") } returns catalogEntry

        val request = service.build("acc-1", criteria, objectMapper.readTree("""{"description":"x"}"""))

        assertThat(request["account_id"].asText()).isEqualTo("acc-1")
        assertThat(request["workflow"].asText()).isEqualTo("DIRECT")
    }

    @Test
    fun `creates staging customer and references it by id when production request has one`() {
        every { catalogSelectionService.select("acc-1", "CARD", "BR", "BRL") } returns catalogEntry
        every { stagingCustomerClient.createTestCustomer("BR") } returns "cus-staging-1"
        val prodRequest = objectMapper.readTree("""{"customer_payer":{"first_name":"Real","email":"real@user.com"}}""")

        val request = service.build("acc-1", criteria, prodRequest)

        assertThat(request["customer_payer"]["id"].asText()).isEqualTo("cus-staging-1")
        assertThat(request["customer_payer"].has("first_name")).isFalse
        assertThat(request.toString()).doesNotContain("real@user.com")
    }

    @Test
    fun `skips customer creation when production request has none`() {
        every { catalogSelectionService.select("acc-1", "CARD", "BR", "BRL") } returns catalogEntry

        val request = service.build("acc-1", criteria, objectMapper.readTree("""{"description":"x"}"""))

        assertThat(request.has("customer_payer")).isFalse
        verify(exactly = 0) { stagingCustomerClient.createTestCustomer(any()) }
    }
}
