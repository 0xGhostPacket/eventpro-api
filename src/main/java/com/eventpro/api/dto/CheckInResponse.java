package com.eventpro.api.dto;

import com.eventpro.api.entity.enums.TicketStatus;

import java.time.Instant;

public record CheckInResponse(
        String ticketCode,
        TicketStatus status,
        Instant controlDate,
        Long agentId,
        String eventTitle,
        String categoryName
) {
}
