package com.eventpro.api.controller;

import com.eventpro.api.dto.AuthResponse;
import com.eventpro.api.dto.UserResponse;
import com.eventpro.api.entity.enums.Role;
import com.eventpro.api.exception.InvalidRequestException;
import com.eventpro.api.exception.InvalidTokenException;
import com.eventpro.api.security.EventProUserDetails;
import com.eventpro.api.security.JwtAuthenticationFilter;
import com.eventpro.api.security.JwtService;
import com.eventpro.api.security.SecurityConfig;
import com.eventpro.api.service.AuthService;
import com.eventpro.api.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({AuthController.class, UserController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class})
class AuthControllerSecurityTest {

    private static final String TEST_SECRET = "dGVzdC1vbmx5LWp3dC1zZWNyZXQta2V5LWZvci1ldmVudHByby0yNTYtYml0cy1taW5pbXVt";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserService userService;

    @Test
    void registerAndLoginAndRefreshAndLogout_endpointsArePublic() throws Exception {
        when(authService.register(any())).thenReturn(
                new AuthResponse("acc-1", "ref-1", "Bearer", 900_000L, 1L, "Sara", "sara@eventpro.ma", "CLIENT")
        );
        when(authService.login(any())).thenReturn(
                new AuthResponse("acc-2", "ref-2", "Bearer", 900_000L, 1L, "Sara", "sara@eventpro.ma", "CLIENT")
        );
        when(authService.refresh(any())).thenReturn(
                new AuthResponse("acc-3", "ref-3", "Bearer", 900_000L, 1L, "Sara", "sara@eventpro.ma", "CLIENT")
        );
        doNothing().when(authService).logout(any());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sara",
                                  "email": "sara@eventpro.ma",
                                  "password": "Password123!",
                                  "role": "CLIENT",
                                  "phone": "+212600000001"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").value("acc-1"))
                .andExpect(jsonPath("$.role").value("CLIENT"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "sara@eventpro.ma", "password": "Password123!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("acc-2"));

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken": "ref-2"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").value("ref-3"));

        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken": "ref-3"}
                                """))
                .andExpect(status().isNoContent());
    }

    @Test
    void registerAdmin_returnsBadRequest() throws Exception {
        when(authService.register(any()))
                .thenThrow(new InvalidRequestException("Public registration is only allowed for CLIENT and ORGANISATEUR roles"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Admin",
                                  "email": "admin@eventpro.ma",
                                  "password": "Password123!",
                                  "role": "ADMIN"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void login_badCredentials_returnsUnauthorized() throws Exception {
        when(authService.login(any())).thenThrow(new BadCredentialsException("Bad credentials"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "sara@eventpro.ma", "password": "wrong"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void refresh_revokedOrInvalidToken_returnsUnauthorized() throws Exception {
        when(authService.refresh(any())).thenThrow(new InvalidTokenException("Refresh token has been revoked"));

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken": "old-revoked"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void protectedEndpoint_requiresValidJwtAccessToken() throws Exception {
        when(userService.getById(1L))
                .thenReturn(new UserResponse(1L, "Sara", "sara@eventpro.ma", "CLIENT", null, "+212600000001"));

        // 1. No token -> 401
        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // 2. Invalid token -> 401
        mockMvc.perform(get("/api/users/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid access token"));

        // 3. Expired token -> 401
        JwtService expiredJwtService = new JwtService();
        ReflectionTestUtils.setField(expiredJwtService, "jwtSecret", TEST_SECRET);
        ReflectionTestUtils.setField(expiredJwtService, "accessExpirationMs", -1000L);
        expiredJwtService.init();
        String expiredToken = expiredJwtService.generateAccessToken(
                new EventProUserDetails(1L, "sara@eventpro.ma", "", Role.CLIENT)
        );
        mockMvc.perform(get("/api/users/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Access token has expired"));

        // 4. Valid ADMIN token -> 200 (since /api/users/** requires ADMIN)
        String validToken = jwtService.generateAccessToken(
                new EventProUserDetails(99L, "admin@eventpro.ma", "", Role.ADMIN)
        );
        mockMvc.perform(get("/api/users/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + validToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("sara@eventpro.ma"));
    }
}
