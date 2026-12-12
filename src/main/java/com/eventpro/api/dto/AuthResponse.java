package com.eventpro.api.dto;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInMs,
        Long userId,
        String name,
        String email,
        String role
) {
}
