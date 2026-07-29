package com.yuno.smarttests.domains

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.OffsetDateTime
import java.util.UUID

@Entity
@Table(name = "test_run")
class TestRun(
    @Id
    val id: UUID = UUID.randomUUID(),
    @Column(name = "account_code")
    val accountCode: String,
    @Column(name = "global_provider")
    val globalProvider: String? = null,
    @Enumerated(EnumType.STRING)
    var status: TestRunStatus = TestRunStatus.RECEIVED,
    @Column(name = "requested_at")
    val requestedAt: OffsetDateTime = OffsetDateTime.now(),
    @Column(name = "completed_at")
    var completedAt: OffsetDateTime? = null,
)
