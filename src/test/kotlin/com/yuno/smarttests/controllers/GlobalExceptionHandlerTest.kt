package com.yuno.smarttests.controllers

import com.yuno.smarttests.domains.exceptions.ConflictException
import com.yuno.smarttests.domains.exceptions.NotFoundException
import com.yuno.smarttests.domains.exceptions.ValidationException
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

class GlobalExceptionHandlerTest {
    private val mockMvc =
        MockMvcBuilders
            .standaloneSetup(ThrowingController())
            .setControllerAdvice(GlobalExceptionHandler())
            .build()

    @Test
    fun `validation exception maps to 400 with details`() {
        mockMvc
            .perform(get("/throw/validation"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.message").value("Duplicated combination"))
            .andExpect(jsonPath("$.details[0]").value("combinations[1]"))
    }

    @Test
    fun `not found exception maps to 404`() {
        mockMvc
            .perform(get("/throw/not-found"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.error").value("NOT_FOUND"))
    }

    @Test
    fun `conflict exception maps to 409`() {
        mockMvc
            .perform(get("/throw/conflict"))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.error").value("CONFLICT"))
    }

    @Test
    fun `unexpected exception maps to 500 without leaking internals`() {
        mockMvc
            .perform(get("/throw/unexpected"))
            .andExpect(status().isInternalServerError)
            .andExpect(jsonPath("$.error").value("INTERNAL_ERROR"))
            .andExpect(jsonPath("$.message").value("Unexpected error"))
    }
}

@RestController
class ThrowingController {
    @GetMapping("/throw/validation")
    fun validation(): Nothing = throw ValidationException("Duplicated combination", listOf("combinations[1]"))

    @GetMapping("/throw/not-found")
    fun notFound(): Nothing = throw NotFoundException("Test run not found")

    @GetMapping("/throw/conflict")
    fun conflict(): Nothing = throw ConflictException("Payment method already exists")

    @GetMapping("/throw/unexpected")
    fun unexpected(): Nothing = throw IllegalStateException("boom")
}
