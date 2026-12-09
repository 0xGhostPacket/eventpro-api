package com.eventpro.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ReservationLineRequest(
        @NotNull Long ticketCategoryPerEventId,
        @Min(1) int quantity
) {
}
