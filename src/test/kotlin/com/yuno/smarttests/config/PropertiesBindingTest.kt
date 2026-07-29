package com.yuno.smarttests.config

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.runner.ApplicationContextRunner

class PropertiesBindingTest {
    private val contextRunner =
        ApplicationContextRunner()
            .withUserConfiguration(PropertiesTestConfiguration::class.java)
            .withPropertyValues(
                "smart-tests.datadog.base-url=https://datadog.test",
                "smart-tests.datadog.api-key=api-key",
                "smart-tests.datadog.application-key=app-key",
                "smart-tests.datadog.prod-indexes=main",
                "smart-tests.datadog.staging-indexes=staging",
                "smart-tests.datadog.search-window-days=7",
                "smart-tests.datadog.connect-timeout-millis=3000",
                "smart-tests.datadog.read-timeout-millis=15000",
                "smart-tests.staging.base-url=https://staging.test",
                "smart-tests.staging.public-key=pk",
                "smart-tests.staging.private-key=sk",
                "smart-tests.staging.connect-timeout-millis=3000",
                "smart-tests.staging.read-timeout-millis=30000",
                "smart-tests.staging.evidence-poll-attempts=5",
                "smart-tests.staging.evidence-poll-delay-millis=3000",
                "smart-tests.replay.executor-pool-size=4",
            )

    @Test
    fun `binds datadog properties including per environment indexes and timeouts`() {
        contextRunner.run { context ->
            val properties = context.getBean(DatadogProperties::class.java)
            assertThat(properties.baseUrl).isEqualTo("https://datadog.test")
            assertThat(properties.prodIndexes).isEqualTo("main")
            assertThat(properties.stagingIndexes).isEqualTo("staging")
            assertThat(properties.searchWindowDays).isEqualTo(7)
            assertThat(properties.connectTimeoutMillis).isEqualTo(3000)
            assertThat(properties.readTimeoutMillis).isEqualTo(15000)
        }
    }

    @Test
    fun `binds staging properties with evidence polling settings`() {
        contextRunner.run { context ->
            val properties = context.getBean(YunoStagingProperties::class.java)
            assertThat(properties.baseUrl).isEqualTo("https://staging.test")
            assertThat(properties.evidencePollAttempts).isEqualTo(5)
            assertThat(properties.evidencePollDelayMillis).isEqualTo(3000)
        }
    }

    @Test
    fun `binds replay executor pool size`() {
        contextRunner.run { context ->
            val properties = context.getBean(ReplayProperties::class.java)
            assertThat(properties.executorPoolSize).isEqualTo(4)
        }
    }
}

@EnableConfigurationProperties(DatadogProperties::class, YunoStagingProperties::class, ReplayProperties::class)
class PropertiesTestConfiguration
