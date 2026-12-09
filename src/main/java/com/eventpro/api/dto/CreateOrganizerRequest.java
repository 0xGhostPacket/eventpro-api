package com.eventpro.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record CreateOrganizerRequest(
        @NotBlank String name,
        @NotBlank @Email String email,
        @NotBlank String organizationName
) {
}
