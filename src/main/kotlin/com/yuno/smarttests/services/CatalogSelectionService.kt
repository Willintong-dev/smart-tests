package com.yuno.smarttests.services

import com.yuno.smarttests.domains.TestPaymentMethod
import com.yuno.smarttests.domains.exceptions.PreparationException
import com.yuno.smarttests.repositories.TestPaymentMethodRepository
import org.springframework.stereotype.Service

@Service
class CatalogSelectionService(
    private val repository: TestPaymentMethodRepository,
) {
    fun select(
        accountCode: String,
        methodType: String,
        country: String,
        currency: String,
    ): TestPaymentMethod {
        val applicable =
            repository
                .findByAccountCodeAndMethodType(accountCode, methodType)
                .filter { it.country == null || it.country == country }
                .filter { it.currency == null || it.currency == currency }
        return applicable
            .sortedWith(compareByDescending<TestPaymentMethod> { specificity(it) }.thenByDescending { it.updatedAt })
            .firstOrNull()
            ?: throw PreparationException(
                "No test payment method configured for $methodType applicable to $country/$currency",
            )
    }

    private fun specificity(entry: TestPaymentMethod): Int {
        val countryScore = if (entry.country != null) 2 else 0
        val currencyScore = if (entry.currency != null) 1 else 0
        return countryScore + currencyScore
    }
}
