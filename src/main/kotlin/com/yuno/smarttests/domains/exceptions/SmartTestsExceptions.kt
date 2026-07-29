package com.yuno.smarttests.domains.exceptions

class ValidationException(
    message: String,
    val details: List<String> = emptyList(),
) : RuntimeException(message)

class NotFoundException(
    message: String,
) : RuntimeException(message)

class ConflictException(
    message: String,
) : RuntimeException(message)

class PreparationException(
    message: String,
) : RuntimeException(message)

class ExecutionException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

class SearchException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
