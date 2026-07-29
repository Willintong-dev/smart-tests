package com.yuno.smarttests.domains.responses

data class ErrorResponse(
    val error: String,
    val message: String,
    val details: List<String>? = null,
)
