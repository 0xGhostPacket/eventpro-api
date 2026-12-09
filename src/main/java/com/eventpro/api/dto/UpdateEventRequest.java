package com.eventpro.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record UpdateEventRequest(
        @NotNull Long organizerId,
        @NotBlank String title,
        String description,
        @NotBlank String location,
        @NotNull Instant startDate,
        @NotNull Instant endDate,
        @NotNull Instant salesOpeningDate,
        @NotNull Instant salesClosingDate
) {
}
