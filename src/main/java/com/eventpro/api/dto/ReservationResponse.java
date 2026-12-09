package com.eventpro.api.dto;

import com.eventpro.api.entity.enums.ReservationStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ReservationResponse(
        Long id,
        String reference,
        Instant creationDate,
        Instant expirationDate,
        ReservationStatus status,
        BigDecimal subtotalAmount,
        BigDecimal discountAmount,
        BigDecimal totalAmount,
        Long clientId,
        String promoCode,
        List<ReservationLineResponse> lines
) {
}
