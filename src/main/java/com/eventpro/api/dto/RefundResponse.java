package com.eventpro.api.dto;

import com.eventpro.api.entity.enums.RefundStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record RefundResponse(
        Long id,
        Long paymentId,
        BigDecimal amount,
        String reason,
        Instant requestDate,
        RefundStatus status
) {
}
