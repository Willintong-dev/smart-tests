package com.yuno.smarttests.services

import com.yuno.smarttests.domains.TestPaymentMethod
import com.yuno.smarttests.domains.exceptions.ConflictException
import com.yuno.smarttests.domains.exceptions.NotFoundException
import com.yuno.smarttests.domains.requests.PaymentMethodRequest
import com.yuno.smarttests.repositories.TestPaymentMethodRepository
import org.springframework.stereotype.Service
import java.time.OffsetDateTime
import java.util.UUID

@Service
class CatalogService(
    private val repository: TestPaymentMethodRepository,
) {
    fun create(
        accountCode: String,
        request: PaymentMethodRequest,
    ): TestPaymentMethod {
        ensureUnique(accountCode, request, excludedId = null)
        return repository.save(
            TestPaymentMethod(
                accountCode = accountCode,
                methodType = request.methodType,
                country = request.country,
                currency = request.currency,
                instrumentData = request.instrumentData,
            ),
        )
    }

    fun list(accountCode: String): List<TestPaymentMethod> = repository.findByAccountCode(accountCode)

    fun update(
        accountCode: String,
        id: UUID,
        request: PaymentMethodRequest,
    ): TestPaymentMethod {
        val entry =
            repository.findByIdAndAccountCode(id, accountCode)
                ?: throw NotFoundException("Payment method $id not found")
        ensureUnique(accountCode, request, excludedId = id)
        entry.methodType = request.methodType
        entry.country = request.country
        entry.currency = request.currency
        entry.instrumentData = request.instrumentData
        entry.updatedAt = OffsetDateTime.now()
        return repository.save(entry)
    }

    fun delete(
        accountCode: String,
        id: UUID,
    ) {
        val entry =
            repository.findByIdAndAccountCode(id, accountCode)
                ?: throw NotFoundException("Payment method $id not found")
        repository.delete(entry)
    }

    private fun ensureUnique(
        accountCode: String,
        request: PaymentMethodRequest,
        excludedId: UUID?,
    ) {
        val duplicated =
            repository
                .findByAccountCodeAndMethodType(accountCode, request.methodType)
                .any { it.id != excludedId && it.country == request.country && it.currency == request.currency }
        if (duplicated) {
            throw ConflictException(
                "Payment method ${request.methodType} for ${request.country ?: "any country"}/" +
                    "${request.currency ?: "any currency"} already exists",
            )
        }
    }
}
