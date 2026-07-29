package com.yuno.smarttests.repositories

import com.yuno.smarttests.domains.TestRun
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface TestRunRepository : JpaRepository<TestRun, UUID> {
    fun findByIdAndAccountCode(
        id: UUID,
        accountCode: String,
    ): TestRun?

    fun findByAccountCodeOrderByRequestedAtDesc(
        accountCode: String,
        pageable: Pageable,
    ): Page<TestRun>
}
