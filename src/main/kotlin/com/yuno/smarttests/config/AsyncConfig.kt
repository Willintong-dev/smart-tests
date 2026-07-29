package com.yuno.smarttests.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor

@Configuration
class AsyncConfig {
    @Bean
    fun replayExecutor(properties: ReplayProperties): ThreadPoolTaskExecutor =
        ThreadPoolTaskExecutor().apply {
            corePoolSize = properties.executorPoolSize
            maxPoolSize = properties.executorPoolSize
            setThreadNamePrefix("replay-")
            initialize()
        }
}
