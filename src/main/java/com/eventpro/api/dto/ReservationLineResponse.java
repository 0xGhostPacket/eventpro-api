package com.eventpro.api.dto;

import java.math.BigDecimal;

public record ReservationLineResponse(
        Long id,
        Long ticketCategoryPerEventId,
        String categoryName,
        int quantity,
        BigDecimal fixedUnitPrice,
        BigDecimal subtotal
) {
}
