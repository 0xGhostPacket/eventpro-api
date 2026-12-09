package com.eventpro.api.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateTicketCategoryRequest(
        @NotBlank String name
) {
}
