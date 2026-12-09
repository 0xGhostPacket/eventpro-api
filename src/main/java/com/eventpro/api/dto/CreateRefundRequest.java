package com.eventpro.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateRefundRequest(
        @NotNull Long paymentId,
        @NotNull Long clientId,
        @NotBlank String reason
) {
}
