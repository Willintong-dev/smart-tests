package com.yuno.smarttests.controllers

import com.yuno.smarttests.domains.requests.PaymentMethodRequest
import com.yuno.smarttests.domains.responses.PaymentMethodResponse
import com.yuno.smarttests.domains.responses.toPaymentMethodResponse
import com.yuno.smarttests.services.CatalogService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/v1/payment-methods")
class PaymentMethodCatalogController(
    private val catalogService: CatalogService,
) {
    @PostMapping
    fun create(
        @RequestHeader("X-Account-Code") accountCode: String,
        @Valid @RequestBody request: PaymentMethodRequest,
    ): ResponseEntity<PaymentMethodResponse> =
        ResponseEntity
            .status(HttpStatus.CREATED)
            .body(toPaymentMethodResponse(catalogService.create(accountCode, request)))

    @GetMapping
    fun list(
        @RequestHeader("X-Account-Code") accountCode: String,
    ): List<PaymentMethodResponse> = catalogService.list(accountCode).map(::toPaymentMethodResponse)

    @PutMapping("/{id}")
    fun update(
        @RequestHeader("X-Account-Code") accountCode: String,
        @PathVariable id: UUID,
        @Valid @RequestBody request: PaymentMethodRequest,
    ): PaymentMethodResponse = toPaymentMethodResponse(catalogService.update(accountCode, id, request))

    @DeleteMapping("/{id}")
    fun delete(
        @RequestHeader("X-Account-Code") accountCode: String,
        @PathVariable id: UUID,
    ): ResponseEntity<Void> {
        catalogService.delete(accountCode, id)
        return ResponseEntity.noContent().build()
    }
}
