package com.eventpro.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CreatePaymentRequest(
        @NotNull Long reservationId,
        @NotNull @DecimalMin("0.00") BigDecimal amount,
        String idempotencyKey
) {
}
