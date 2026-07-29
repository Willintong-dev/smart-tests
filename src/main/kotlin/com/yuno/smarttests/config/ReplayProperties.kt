package com.yuno.smarttests.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "smart-tests.replay")
data class ReplayProperties(
    val executorPoolSize: Int,
)
