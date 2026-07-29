package com.yuno.smarttests.repositories

import com.yuno.smarttests.domains.TestPaymentMethod
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface TestPaymentMethodRepository : JpaRepository<TestPaymentMethod, UUID> {
    fun findByAccountCode(accountCode: String): List<TestPaymentMethod>

    fun findByAccountCodeAndMethodType(
        accountCode: String,
        methodType: String,
    ): List<TestPaymentMethod>

    fun findByIdAndAccountCode(
        id: UUID,
        accountCode: String,
    ): TestPaymentMethod?
}
