package com.yuno.smarttests.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "smart-tests.staging")
data class YunoStagingProperties(
    val baseUrl: String,
    val publicKey: String,
    val privateKey: String,
    val connectTimeoutMillis: Int,
    val readTimeoutMillis: Int,
    val evidencePollAttempts: Int,
    val evidencePollDelayMillis: Long,
)
