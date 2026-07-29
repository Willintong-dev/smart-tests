package com.yuno.smarttests.domains.requests

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty

data class CreateTestRunRequest(
    val provider: String? = null,
    @field:NotEmpty
    @field:Valid
    val combinations: List<CombinationRequest> = emptyList(),
)

data class CombinationRequest(
    @field:NotBlank
    val methodType: String = "",
    @field:NotBlank
    val country: String = "",
    @field:NotBlank
    val currency: String = "",
    val provider: String? = null,
)
