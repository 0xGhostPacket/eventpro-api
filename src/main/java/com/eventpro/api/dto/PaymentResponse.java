package com.eventpro.api.dto;

import com.eventpro.api.entity.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PaymentResponse(
        Long id,
        String reference,
        String idempotencyKey,
        Long reservationId,
        BigDecimal amount,
        Instant paymentDate,
        PaymentStatus status,
        List<TicketResponse> tickets
) {
}
