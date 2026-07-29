package com.yuno.smarttests.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestClient

@Configuration
class RestClientConfig {
    @Bean
    fun datadogRestClient(properties: DatadogProperties): RestClient =
        RestClient
            .builder()
            .baseUrl(properties.baseUrl)
            .requestFactory(requestFactory(properties.connectTimeoutMillis, properties.readTimeoutMillis))
            .defaultHeader("DD-API-KEY", properties.apiKey)
            .defaultHeader("DD-APPLICATION-KEY", properties.applicationKey)
            .build()

    @Bean
    fun stagingRestClient(properties: YunoStagingProperties): RestClient =
        RestClient
            .builder()
            .baseUrl(properties.baseUrl)
            .requestFactory(requestFactory(properties.connectTimeoutMillis, properties.readTimeoutMillis))
            .defaultHeader("public-api-key", properties.publicKey)
            .defaultHeader("private-secret-key", properties.privateKey)
            .build()

    private fun requestFactory(
        connectTimeoutMillis: Int,
        readTimeoutMillis: Int,
    ): SimpleClientHttpRequestFactory =
        SimpleClientHttpRequestFactory().apply {
            setConnectTimeout(connectTimeoutMillis)
            setReadTimeout(readTimeoutMillis)
        }
}
