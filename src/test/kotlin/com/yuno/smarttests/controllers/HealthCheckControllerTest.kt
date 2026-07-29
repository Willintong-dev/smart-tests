package com.yuno.smarttests.controllers

import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.setup.MockMvcBuilders

class HealthCheckControllerTest {
    private val mockMvc = MockMvcBuilders.standaloneSetup(HealthCheckController()).build()

    @Test
    fun `health returns UP`() {
        mockMvc
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                    .get("/health"),
            ).andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers
                    .status()
                    .isOk,
            ).andExpect(
                org.springframework.test.web.servlet.result.MockMvcResultMatchers
                    .jsonPath("$.status")
                    .value("UP"),
            )
    }
}
