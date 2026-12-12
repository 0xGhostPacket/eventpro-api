package com.eventpro.api.controller;

import com.eventpro.api.dto.CreatePaymentRequest;
import com.eventpro.api.dto.PaymentResponse;
import com.eventpro.api.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CLIENT', 'ADMIN')")
@Tag(name = "Payments", description = "Idempotent reservation payment processing and digital ticket issuance")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Process payment for a pending reservation and issue digital tickets")
    public PaymentResponse processPayment(
            @Valid @RequestBody CreatePaymentRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader) {
        String effectiveKey = (request.idempotencyKey() != null && !request.idempotencyKey().isBlank())
                ? request.idempotencyKey()
                : idempotencyKeyHeader;
        CreatePaymentRequest effectiveRequest = new CreatePaymentRequest(
                request.reservationId(),
                request.amount(),
                effectiveKey
        );
        return paymentService.processPayment(effectiveRequest);
    }

    @GetMapping("/{paymentId}")
    @Operation(summary = "Get payment details and issued tickets by ID")
    public PaymentResponse getById(@PathVariable Long paymentId) {
        return paymentService.getById(paymentId);
    }
}
