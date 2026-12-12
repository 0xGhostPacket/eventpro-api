package com.eventpro.api.security;

import com.eventpro.api.entity.enums.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String TEST_SECRET = "dGVzdC1vbmx5LWp3dC1zZWNyZXQta2V5LWZvci1ldmVudHByby0yNTYtYml0cy1taW5pbXVt";

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "jwtSecret", TEST_SECRET);
        ReflectionTestUtils.setField(jwtService, "accessExpirationMs", 900_000L);
        jwtService.init();
    }

    @Test
    void generateAndValidateToken_extractsIdentityAndRole() {
        EventProUserDetails user = new EventProUserDetails(42L, "sara@eventpro.ma", "", Role.CLIENT);

        String token = jwtService.generateAccessToken(user);
        Claims claims = jwtService.parseAndValidate(token);

        assertThat(jwtService.extractEmail(claims)).isEqualTo("sara@eventpro.ma");
        assertThat(jwtService.extractUserId(claims)).isEqualTo(42L);
        assertThat(jwtService.extractRole(claims)).isEqualTo(Role.CLIENT);
        assertThat(claims.getExpiration().getTime() - claims.getIssuedAt().getTime()).isEqualTo(900_000L);
    }

    @Test
    void parseAndValidate_whenTampered_throwsJwtException() {
        EventProUserDetails user = new EventProUserDetails(42L, "sara@eventpro.ma", "", Role.CLIENT);
        String token = jwtService.generateAccessToken(user);
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThatThrownBy(() -> jwtService.parseAndValidate(tampered))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void parseAndValidate_whenExpired_throwsExpiredJwtException() {
        JwtService shortLived = new JwtService();
        ReflectionTestUtils.setField(shortLived, "jwtSecret", TEST_SECRET);
        ReflectionTestUtils.setField(shortLived, "accessExpirationMs", -1000L);
        shortLived.init();

        EventProUserDetails user = new EventProUserDetails(42L, "sara@eventpro.ma", "", Role.CLIENT);
        String expiredToken = shortLived.generateAccessToken(user);

        assertThatThrownBy(() -> jwtService.parseAndValidate(expiredToken))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void init_whenSecretTooShort_throwsIllegalStateException() {
        JwtService weak = new JwtService();
        ReflectionTestUtils.setField(weak, "jwtSecret", "short-secret");
        ReflectionTestUtils.setField(weak, "accessExpirationMs", 900_000L);

        assertThatThrownBy(weak::init)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("256 bits");
    }
}
