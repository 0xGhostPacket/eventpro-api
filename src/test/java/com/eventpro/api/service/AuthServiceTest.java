package com.eventpro.api.service;

import com.eventpro.api.dto.AuthResponse;
import com.eventpro.api.dto.LoginRequest;
import com.eventpro.api.dto.RefreshTokenRequest;
import com.eventpro.api.dto.RegisterRequest;
import com.eventpro.api.entity.Client;
import com.eventpro.api.entity.Organizer;
import com.eventpro.api.entity.RefreshToken;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private OrganizerRepository organizerRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private AuthenticationManager authenticationManager;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "jwtSecret",
                "dGVzdC1vbmx5LWp3dC1zZWNyZXQta2V5LWZvci1ldmVudHByby0yNTYtYml0cy1taW5pbXVt");
        ReflectionTestUtils.setField(jwtService, "accessExpirationMs", 900_000L);
        jwtService.init();

        authService = new AuthService(
                userRepository,
                clientRepository,
                organizerRepository,
                refreshTokenRepository,
                passwordEncoder,
                authenticationManager,
                jwtService
        );
        ReflectionTestUtils.setField(authService, "refreshExpirationMs", 604_800_000L);
    }

    @Test
    void registerClient_hashesPasswordAndStoresOnlySha256RefreshToken() {
        when(userRepository.existsByEmailIgnoreCase("sara@eventpro.ma")).thenReturn(false);
        when(clientRepository.save(any(Client.class))).thenAnswer(inv -> {
            Client c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse response = authService.register(new RegisterRequest(
                "Sara", "sara@eventpro.ma", "StrongPass123!", Role.CLIENT, "+212600000001", null
        ));

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.role()).isEqualTo("CLIENT");

        ArgumentCaptor<Client> clientCaptor = ArgumentCaptor.forClass(Client.class);
        verify(clientRepository).save(clientCaptor.capture());
        assertThat(passwordEncoder.matches("StrongPass123!", clientCaptor.getValue().getPassword())).isTrue();

        ArgumentCaptor<RefreshToken> tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(tokenCaptor.capture());
        String storedHash = tokenCaptor.getValue().getTokenHash();
        assertThat(storedHash).isNotEqualTo(response.refreshToken());
        assertThat(storedHash).isEqualTo(AuthService.sha256Hex(response.refreshToken()));
        assertThat(storedHash).hasSize(64);
    }

    @Test
    void registerOrganizer_succeeds() {
        when(userRepository.existsByEmailIgnoreCase("amina@org.ma")).thenReturn(false);
        when(organizerRepository.save(any(Organizer.class))).thenAnswer(inv -> {
            Organizer o = inv.getArgument(0);
            o.setId(2L);
            return o;
        });
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse response = authService.register(new RegisterRequest(
                "Amina", "amina@org.ma", "StrongPass123!", Role.ORGANISATEUR, null, "Atlas Events"
        ));

        assertThat(response.role()).isEqualTo("ORGANISATEUR");
        assertThat(response.userId()).isEqualTo(2L);
    }

    @Test
    void registerAdminOrAgent_isRejected() {
        assertThatThrownBy(() -> authService.register(new RegisterRequest(
                "Admin", "admin@eventpro.ma", "StrongPass123!", Role.ADMIN, null, null
        ))).isInstanceOf(InvalidRequestException.class);

        assertThatThrownBy(() -> authService.register(new RegisterRequest(
                "Agent", "agent@eventpro.ma", "StrongPass123!", Role.AGENT, null, null
        ))).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void register_duplicateEmail_throwsConflict() {
        when(userRepository.existsByEmailIgnoreCase("sara@eventpro.ma")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest(
                "Sara", "sara@eventpro.ma", "StrongPass123!", Role.CLIENT, "+212600000001", null
        ))).isInstanceOf(BusinessConflictException.class);
    }

    @Test
    void login_validCredentials_returnsTokens() {
        Client client = Client.builder().id(1L).name("Sara").email("sara@eventpro.ma").password("hash").phone("+2126").build();
        EventProUserDetails principal = EventProUserDetails.fromUser(client);

        when(authenticationManager.authenticate(any()))
                .thenReturn(new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        when(userRepository.findById(1L)).thenReturn(Optional.of(client));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse response = authService.login(new LoginRequest("sara@eventpro.ma", "StrongPass123!"));

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.email()).isEqualTo("sara@eventpro.ma");
    }

    @Test
    void login_invalidCredentials_throwsBadCredentials() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("sara@eventpro.ma", "wrong")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void refresh_rotatesTokenAndRevokesOld() {
        Client client = Client.builder().id(1L).name("Sara").email("sara@eventpro.ma").password("hash").phone("+2126").build();
        String rawOld = "old-refresh-token";
        RefreshToken existing = RefreshToken.builder()
                .id(10L)
                .tokenHash(AuthService.sha256Hex(rawOld))
                .user(client)
                .createdAt(Instant.now().minus(1, ChronoUnit.HOURS))
                .expiresAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .revoked(false)
                .build();

        when(refreshTokenRepository.findByTokenHashForUpdate(AuthService.sha256Hex(rawOld)))
                .thenReturn(Optional.of(existing));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse rotated = authService.refresh(new RefreshTokenRequest(rawOld));

        assertThat(existing.isRevoked()).isTrue();
        assertThat(rotated.refreshToken()).isNotEqualTo(rawOld);
        assertThat(rotated.accessToken()).isNotBlank();
    }

    @Test
    void refresh_whenTokenRevokedOrExpired_throwsInvalidToken() {
        Client client = Client.builder().id(1L).name("Sara").email("sara@eventpro.ma").password("hash").phone("+2126").build();
        RefreshToken revoked = RefreshToken.builder()
                .id(10L)
                .tokenHash(AuthService.sha256Hex("revoked-token"))
                .user(client)
                .createdAt(Instant.now().minus(1, ChronoUnit.HOURS))
                .expiresAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .revoked(true)
                .build();
        RefreshToken expired = RefreshToken.builder()
                .id(11L)
                .tokenHash(AuthService.sha256Hex("expired-token"))
                .user(client)
                .createdAt(Instant.now().minus(10, ChronoUnit.DAYS))
                .expiresAt(Instant.now().minus(1, ChronoUnit.MINUTES))
                .revoked(false)
                .build();

        when(refreshTokenRepository.findByTokenHashForUpdate(AuthService.sha256Hex("revoked-token")))
                .thenReturn(Optional.of(revoked));
        when(refreshTokenRepository.findByTokenHashForUpdate(AuthService.sha256Hex("expired-token")))
                .thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest("revoked-token")))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("revoked");

        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest("expired-token")))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void logout_revokesToken() {
        Client client = Client.builder().id(1L).name("Sara").email("sara@eventpro.ma").password("hash").phone("+2126").build();
        RefreshToken token = RefreshToken.builder()
                .id(10L)
                .tokenHash(AuthService.sha256Hex("active-token"))
                .user(client)
                .createdAt(Instant.now())
                .expiresAt(Instant.now().plus(7, ChronoUnit.DAYS))
                .revoked(false)
                .build();

        when(refreshTokenRepository.findByTokenHashForUpdate(AuthService.sha256Hex("active-token")))
                .thenReturn(Optional.of(token));

        authService.logout(new RefreshTokenRequest("active-token"));

        assertThat(token.isRevoked()).isTrue();
        verify(refreshTokenRepository).save(token);
    }
}
