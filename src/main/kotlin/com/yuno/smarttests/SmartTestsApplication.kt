package com.yuno.smarttests

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableAsync

@SpringBootApplication
@EnableAsync
@ConfigurationPropertiesScan
class SmartTestsApplication

fun main(args: Array<String>) {
    runApplication<SmartTestsApplication>(*args)
}
