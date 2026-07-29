package com.yuno.smarttests.repositories

import com.yuno.smarttests.domains.TestCombination
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface TestCombinationRepository : JpaRepository<TestCombination, UUID> {
    fun findByTestRunIdOrderByPosition(testRunId: UUID): List<TestCombination>
}
