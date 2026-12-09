package com.eventpro.api.dto;

import com.eventpro.api.entity.enums.EventStatus;

import java.time.Instant;
import java.util.List;

public record EventResponse(
        Long id,
        String title,
        String description,
        String location,
        Instant startDate,
        Instant endDate,
        Instant salesOpeningDate,
        Instant salesClosingDate,
        EventStatus status,
        Long organizerId,
        String organizerName,
        String organizationName,
        List<EventCategoryResponse> categories
) {
}
