package com.yuno.smarttests.controllers

import com.yuno.smarttests.domains.responses.HealthCheckResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
class HealthCheckController {
    @GetMapping("/health")
    fun health(): HealthCheckResponse = HealthCheckResponse(status = "UP")
}
