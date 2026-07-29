package com.yuno.smarttests.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "smart-tests.datadog")
data class DatadogProperties(
    val baseUrl: String,
    val apiKey: String,
    val applicationKey: String,
    val prodIndexes: String,
    val stagingIndexes: String,
    val searchWindowDays: Long,
    val connectTimeoutMillis: Int,
    val readTimeoutMillis: Int,
)
