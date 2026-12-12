package com.eventpro.api.security;

import com.eventpro.api.entity.enums.Role;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class AuthenticatedUserProvider {

    public Optional<EventProUserDetails> getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof EventProUserDetails userDetails) {
            return Optional.of(userDetails);
        }
        return Optional.empty();
    }

    public EventProUserDetails requireCurrentUser() {
        return getCurrentUser()
                .orElseThrow(() -> new AccessDeniedException("Authentication is required"));
    }

    public boolean isAdmin() {
        return getCurrentUser()
                .map(u -> u.getRole() == Role.ADMIN)
                .orElse(false);
    }
}
