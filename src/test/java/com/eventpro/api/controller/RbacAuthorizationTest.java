package com.eventpro.api.controller;

import com.eventpro.api.dto.CheckInResponse;
import com.eventpro.api.dto.EventResponse;
import com.eventpro.api.dto.PaymentResponse;
import com.eventpro.api.dto.PromotionResponse;
import com.eventpro.api.dto.RefundResponse;
import com.eventpro.api.dto.ReservationResponse;
import com.eventpro.api.dto.TicketResponse;
import com.eventpro.api.entity.enums.DiscountType;
import com.eventpro.api.entity.enums.EventStatus;
import com.eventpro.api.entity.enums.PaymentStatus;
import com.eventpro.api.entity.enums.RefundStatus;
import com.eventpro.api.entity.enums.ReservationStatus;
import com.eventpro.api.entity.enums.Role;
import com.eventpro.api.entity.enums.TicketStatus;
import com.eventpro.api.security.EventProUserDetails;
import com.eventpro.api.security.JwtAuthenticationFilter;
import com.eventpro.api.security.JwtService;
import com.eventpro.api.security.SecurityConfig;
import com.eventpro.api.service.AuthService;
import com.eventpro.api.service.EventService;
import com.eventpro.api.service.PaymentService;
import com.eventpro.api.service.PromotionService;
import com.eventpro.api.service.RefundService;
import com.eventpro.api.service.ReservationService;
import com.eventpro.api.service.TicketCategoryService;
import com.eventpro.api.service.TicketService;
import com.eventpro.api.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({
        AuthController.class,
        UserController.class,
        TicketCategoryController.class,
        EventController.class,
        PromotionController.class,
        ReservationController.class,
        PaymentController.class,
        TicketController.class,
        RefundController.class
})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class})
class RbacAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean private AuthService authService;
    @MockitoBean private UserService userService;
    @MockitoBean private TicketCategoryService ticketCategoryService;
    @MockitoBean private EventService eventService;
    @MockitoBean private PromotionService promotionService;
    @MockitoBean private ReservationService reservationService;
    @MockitoBean private PaymentService paymentService;
    @MockitoBean private TicketService ticketService;
    @MockitoBean private RefundService refundService;

    private String clientToken;
    private String organizerToken;
    private String agentToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        clientToken = "Bearer " + jwtService.generateAccessToken(new EventProUserDetails(1L, "client@ep.ma", "", Role.CLIENT));
        organizerToken = "Bearer " + jwtService.generateAccessToken(new EventProUserDetails(2L, "org@ep.ma", "", Role.ORGANISATEUR));
        agentToken = "Bearer " + jwtService.generateAccessToken(new EventProUserDetails(3L, "agent@ep.ma", "", Role.AGENT));
        adminToken = "Bearer " + jwtService.generateAccessToken(new EventProUserDetails(4L, "admin@ep.ma", "", Role.ADMIN));

        Instant now = Instant.now();
        when(eventService.list(any())).thenReturn(List.of());
        when(eventService.getById(1L)).thenReturn(new EventResponse(
                1L, "Tech Conf", "Desc", "Casablanca",
                now.plus(5, ChronoUnit.DAYS), now.plus(6, ChronoUnit.DAYS),
                now.minus(1, ChronoUnit.DAYS), now.plus(4, ChronoUnit.DAYS),
                EventStatus.PUBLISHED, 2L, "Org", "OrgCo", List.of()
        ));
        when(eventService.create(any())).thenReturn(new EventResponse(
                1L, "Tech Conf", "Desc", "Casablanca",
                now.plus(5, ChronoUnit.DAYS), now.plus(6, ChronoUnit.DAYS),
                now.minus(1, ChronoUnit.DAYS), now.plus(4, ChronoUnit.DAYS),
                EventStatus.DRAFT, 2L, "Org", "OrgCo", List.of()
        ));
        when(eventService.publish(1L)).thenReturn(new EventResponse(
                1L, "Tech Conf", "Desc", "Casablanca",
                now.plus(5, ChronoUnit.DAYS), now.plus(6, ChronoUnit.DAYS),
                now.minus(1, ChronoUnit.DAYS), now.plus(4, ChronoUnit.DAYS),
                EventStatus.PUBLISHED, 2L, "Org", "OrgCo", List.of()
        ));
        when(promotionService.listAll()).thenReturn(List.of(
                new PromotionResponse(1L, "PROMO10", DiscountType.PERCENTAGE, new BigDecimal("10.00"),
                        now, now.plus(5, ChronoUnit.DAYS), 10, 0, 2L)
        ));
        when(promotionService.create(any())).thenReturn(
                new PromotionResponse(1L, "PROMO10", DiscountType.PERCENTAGE, new BigDecimal("10.00"),
                        now, now.plus(5, ChronoUnit.DAYS), 10, 0, 2L)
        );
        when(reservationService.create(any())).thenReturn(new ReservationResponse(
                10L, "RES-1", now, now.plus(10, ChronoUnit.MINUTES), ReservationStatus.PENDING_PAYMENT,
                new BigDecimal("100.00"), BigDecimal.ZERO, new BigDecimal("100.00"), 1L, null, List.of()
        ));
        when(paymentService.processPayment(any())).thenReturn(new PaymentResponse(
                1L, "PAY-1", "k1", 10L, new BigDecimal("100.00"), now, PaymentStatus.SUCCESS, List.of()
        ));
        when(ticketService.getByCode("TKT-1")).thenReturn(new TicketResponse(
                1L, "TKT-1", now, null, TicketStatus.VALID, 1L, 1L, "VIP", 1L, "Tech Conf"
        ));
        when(ticketService.checkIn(any())).thenReturn(new CheckInResponse(
                "TKT-1", TicketStatus.USED, now, 3L, "Tech Conf", "VIP"
        ));
        when(refundService.requestRefund(any())).thenReturn(new RefundResponse(
                1L, 1L, new BigDecimal("100.00"), "Reason", now, RefundStatus.APPROVED
        ));
        when(userService.listAll(any())).thenReturn(Page.empty());
    }

    @Test
    void publicEndpoints_allowAnonymousAccess() throws Exception {
        mockMvc.perform(get("/api/events")).andExpect(status().isOk());
        mockMvc.perform(get("/api/events/1")).andExpect(status().isOk());
    }

    @Test
    void clientPermissions_enforcedCorrectly() throws Exception {
        mockMvc.perform(post("/api/reservations")
                        .header(HttpHeaders.AUTHORIZATION, clientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clientId":1,"lines":[{"ticketCategoryPerEventId":1,"quantity":1}]}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/promotions").header(HttpHeaders.AUTHORIZATION, clientToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/tickets/TKT-1").header(HttpHeaders.AUTHORIZATION, clientToken))
                .andExpect(status().isOk());

        // Forbidden operations for CLIENT
        mockMvc.perform(post("/api/events")
                        .header(HttpHeaders.AUTHORIZATION, clientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(post("/api/check-in")
                        .header(HttpHeaders.AUTHORIZATION, clientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ticketCode":"TKT-1","agentId":3}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users").header(HttpHeaders.AUTHORIZATION, clientToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void organizerPermissions_enforcedCorrectly() throws Exception {
        Instant now = Instant.now();
        mockMvc.perform(post("/api/events")
                        .header(HttpHeaders.AUTHORIZATION, organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizerId": 2,
                                  "title": "Tech Conf",
                                  "location": "Casablanca",
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "salesOpeningDate": "%s",
                                  "salesClosingDate": "%s"
                                }
                                """.formatted(
                                now.plus(5, ChronoUnit.DAYS), now.plus(6, ChronoUnit.DAYS),
                                now.plus(1, ChronoUnit.DAYS), now.plus(4, ChronoUnit.DAYS))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/events/1/publish").header(HttpHeaders.AUTHORIZATION, organizerToken))
                .andExpect(status().isOk());

        // Forbidden for ORGANISATEUR
        mockMvc.perform(post("/api/reservations")
                        .header(HttpHeaders.AUTHORIZATION, organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clientId":1,"lines":[{"ticketCategoryPerEventId":1,"quantity":1}]}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/check-in")
                        .header(HttpHeaders.AUTHORIZATION, organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ticketCode":"TKT-1","agentId":3}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void agentPermissions_enforcedCorrectly() throws Exception {
        mockMvc.perform(post("/api/check-in")
                        .header(HttpHeaders.AUTHORIZATION, agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ticketCode":"TKT-1","agentId":3}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/tickets/TKT-1").header(HttpHeaders.AUTHORIZATION, agentToken))
                .andExpect(status().isOk());

        // Forbidden for AGENT
        mockMvc.perform(post("/api/reservations")
                        .header(HttpHeaders.AUTHORIZATION, agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clientId":1,"lines":[{"ticketCategoryPerEventId":1,"quantity":1}]}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/events")
                        .header(HttpHeaders.AUTHORIZATION, agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/refunds")
                        .header(HttpHeaders.AUTHORIZATION, agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paymentId":1,"clientId":1,"reason":"Test"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminPermissions_allowedAcrossAllEndpoints() throws Exception {
        mockMvc.perform(get("/api/users").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/events/1/publish").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/reservations")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clientId":1,"lines":[{"ticketCategoryPerEventId":1,"quantity":1}]}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/check-in")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ticketCode":"TKT-1","agentId":3}
                                """))
                .andExpect(status().isOk());
    }
}
