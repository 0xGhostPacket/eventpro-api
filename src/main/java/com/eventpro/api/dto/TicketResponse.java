package com.eventpro.api.dto;

import com.eventpro.api.entity.enums.TicketStatus;

import java.time.Instant;

public record TicketResponse(
        Long id,
        String code,
        Instant issueDate,
        Instant controlDate,
        TicketStatus status,
        Long reservationLineId,
        Long ticketCategoryPerEventId,
        String categoryName,
        Long eventId,
        String eventTitle
) {
}
