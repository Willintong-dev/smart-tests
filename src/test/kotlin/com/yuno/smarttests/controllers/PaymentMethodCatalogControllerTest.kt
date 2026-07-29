package com.yuno.smarttests.controllers

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.PropertyNamingStrategies
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import com.yuno.smarttests.domains.TestPaymentMethod
import com.yuno.smarttests.domains.exceptions.ConflictException
import com.yuno.smarttests.domains.exceptions.NotFoundException
import com.yuno.smarttests.services.CatalogService
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.util.UUID

class PaymentMethodCatalogControllerTest {
    private val service = mockk<CatalogService>()
    private val objectMapper =
        ObjectMapper()
            .registerKotlinModule()
            .registerModule(JavaTimeModule())
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
    private val mockMvc =
        MockMvcBuilders
            .standaloneSetup(PaymentMethodCatalogController(service))
            .setControllerAdvice(GlobalExceptionHandler())
            .setMessageConverters(MappingJackson2HttpMessageConverter(objectMapper))
            .build()

    private val entry =
        TestPaymentMethod(
            accountCode = "acc-1",
            methodType = "CARD",
            country = "BR",
            currency = "BRL",
            instrumentData = objectMapper.readTree("""{"card":{"number":"4111111111111111"}}"""),
        )

    private val validBody =
        """
        {"method_type":"CARD","country":"BR","currency":"BRL","instrument_data":{"card":{"number":"4111111111111111"}}}
        """.trimIndent()

    @Test
    fun `create returns 201 with entry`() {
        every { service.create("acc-1", any()) } returns entry

        mockMvc
            .perform(
                post("/v1/payment-methods")
                    .header("X-Account-Code", "acc-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(validBody),
            ).andExpect(status().isCreated)
            .andExpect(jsonPath("$.id").value(entry.id.toString()))
            .andExpect(jsonPath("$.method_type").value("CARD"))
    }

    @Test
    fun `create without method type is 400`() {
        mockMvc
            .perform(
                post("/v1/payment-methods")
                    .header("X-Account-Code", "acc-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"instrument_data":{}}"""),
            ).andExpect(status().isBadRequest)
    }

    @Test
    fun `duplicated entry is 409`() {
        every { service.create("acc-1", any()) } throws ConflictException("Payment method CARD for BR/BRL already exists")

        mockMvc
            .perform(
                post("/v1/payment-methods")
                    .header("X-Account-Code", "acc-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(validBody),
            ).andExpect(status().isConflict)
            .andExpect(jsonPath("$.error").value("CONFLICT"))
    }

    @Test
    fun `list returns account entries`() {
        every { service.list("acc-1") } returns listOf(entry)

        mockMvc
            .perform(get("/v1/payment-methods").header("X-Account-Code", "acc-1"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].id").value(entry.id.toString()))
    }

    @Test
    fun `update returns updated entry`() {
        every { service.update("acc-1", entry.id, any()) } returns entry

        mockMvc
            .perform(
                put("/v1/payment-methods/${entry.id}")
                    .header("X-Account-Code", "acc-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(validBody),
            ).andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(entry.id.toString()))
    }

    @Test
    fun `update of unknown entry is 404`() {
        val id = UUID.randomUUID()
        every { service.update("acc-1", id, any()) } throws NotFoundException("Payment method $id not found")

        mockMvc
            .perform(
                put("/v1/payment-methods/$id")
                    .header("X-Account-Code", "acc-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(validBody),
            ).andExpect(status().isNotFound)
    }

    @Test
    fun `delete returns 204`() {
        every { service.delete("acc-1", entry.id) } returns Unit

        mockMvc
            .perform(delete("/v1/payment-methods/${entry.id}").header("X-Account-Code", "acc-1"))
            .andExpect(status().isNoContent)
    }
}
