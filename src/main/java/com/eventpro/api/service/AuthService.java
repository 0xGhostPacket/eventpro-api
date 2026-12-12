package com.eventpro.api.service;

import com.eventpro.api.dto.AuthResponse;
import com.eventpro.api.dto.LoginRequest;
import com.eventpro.api.dto.RefreshTokenRequest;
import com.eventpro.api.dto.RegisterRequest;
import com.eventpro.api.entity.Client;
import com.eventpro.api.entity.Organizer;
import com.eventpro.api.entity.RefreshToken;
import com.eventpro.api.entity.User;
import com.eventpro.api.entity.enums.Role;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.InvalidRequestException;
import com.eventpro.api.exception.InvalidTokenException;
import com.eventpro.api.repository.ClientRepository;
import com.eventpro.api.repository.OrganizerRepository;
import com.eventpro.api.repository.RefreshTokenRepository;
import com.eventpro.api.repository.UserRepository;
import com.eventpro.api.security.EventProUserDetails;
import com.eventpro.api.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int REFRESH_TOKEN_BYTES = 32;

    private final UserRepository userRepository;
    private final ClientRepository clientRepository;
    private final OrganizerRepository organizerRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    @Value("${jwt.refresh-expiration-ms:604800000}")
    private long refreshExpirationMs;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.role() != Role.CLIENT && request.role() != Role.ORGANISATEUR) {
            throw new InvalidRequestException("Public registration is only allowed for CLIENT and ORGANISATEUR roles");
        }

        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new BusinessConflictException("Email already registered: " + normalizedEmail);
        }

        String encodedPassword = passwordEncoder.encode(request.password());
        User savedUser;

        if (request.role() == Role.CLIENT) {
            if (request.phone() == null || request.phone().isBlank()) {
                throw new InvalidRequestException("Phone is required for CLIENT registration");
            }
            savedUser = clientRepository.save(Client.builder()
                    .name(request.name().trim())
                    .email(normalizedEmail)
                    .password(encodedPassword)
                    .phone(request.phone().trim())
                    .build());
        } else {
            if (request.organizationName() == null || request.organizationName().isBlank()) {
                throw new InvalidRequestException("organizationName is required for ORGANISATEUR registration");
            }
            savedUser = organizerRepository.save(Organizer.builder()
                    .name(request.name().trim())
                    .email(normalizedEmail)
                    .password(encodedPassword)
                    .organizationName(request.organizationName().trim())
                    .build());
        }

        return issueTokenPair(savedUser);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );

        EventProUserDetails userDetails = (EventProUserDetails) authentication.getPrincipal();
        User user = userRepository.findById(userDetails.getId())
                .orElseThrow(() -> new InvalidTokenException("Authenticated user not found"));

        return issueTokenPair(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request) {
        String tokenHash = sha256Hex(request.refreshToken().trim());
        RefreshToken existing = refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(() -> new InvalidTokenException("Invalid refresh token"));

        Instant now = Instant.now();
        if (existing.isRevoked()) {
            throw new InvalidTokenException("Refresh token has been revoked");
        }
        if (existing.isExpiredAt(now)) {
            existing.revoke();
            refreshTokenRepository.save(existing);
            throw new InvalidTokenException("Refresh token has expired");
        }

        existing.revoke();
        refreshTokenRepository.save(existing);

        return issueTokenPair(existing.getUser());
    }

    @Transactional
    public void logout(RefreshTokenRequest request) {
        String tokenHash = sha256Hex(request.refreshToken().trim());
        RefreshToken existing = refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(() -> new InvalidTokenException("Invalid refresh token"));
        if (!existing.isRevoked()) {
            existing.revoke();
            refreshTokenRepository.save(existing);
        }
    }

    private AuthResponse issueTokenPair(User user) {
        EventProUserDetails userDetails = EventProUserDetails.fromUser(user);
        String accessToken = jwtService.generateAccessToken(userDetails);

        String rawRefreshToken = generateOpaqueToken();
        String refreshTokenHash = sha256Hex(rawRefreshToken);
        Instant now = Instant.now();

        refreshTokenRepository.save(RefreshToken.builder()
                .tokenHash(refreshTokenHash)
                .user(user)
                .createdAt(now)
                .expiresAt(now.plusMillis(refreshExpirationMs))
                .revoked(false)
                .build());

        return new AuthResponse(
                accessToken,
                rawRefreshToken,
                "Bearer",
                jwtService.getAccessExpirationMs(),
                user.getId(),
                user.getName(),
                user.getEmail(),
                userDetails.getRole().name()
        );
    }

    private String generateOpaqueToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
