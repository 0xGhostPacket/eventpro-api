package com.eventpro.api.controller;

import com.eventpro.api.dto.CheckInResponse;
import com.eventpro.api.dto.EventResponse;
import com.eventpro.api.dto.PaymentResponse;
import com.eventpro.api.dto.PromotionResponse;
import com.eventpro.api.dto.RefundResponse;
import com.eventpro.api.dto.ReservationResponse;
import com.eventpro.api.dto.TicketCategoryResponse;
import com.eventpro.api.dto.TicketResponse;
import com.eventpro.api.dto.UserResponse;
import com.eventpro.api.entity.enums.DiscountType;
import com.eventpro.api.entity.enums.EventStatus;
import com.eventpro.api.entity.enums.PaymentStatus;
import com.eventpro.api.entity.enums.RefundStatus;
import com.eventpro.api.entity.enums.ReservationStatus;
import com.eventpro.api.entity.enums.TicketStatus;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.ResourceNotFoundException;
import com.eventpro.api.exception.TicketAlreadyUsedException;
import com.eventpro.api.security.JwtService;
import com.eventpro.api.service.EventService;
import com.eventpro.api.service.PaymentService;
import com.eventpro.api.service.PromotionService;
import com.eventpro.api.service.RefundService;
import com.eventpro.api.service.ReservationService;
import com.eventpro.api.service.TicketCategoryService;
import com.eventpro.api.service.TicketService;
import com.eventpro.api.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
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
        UserController.class,
        TicketCategoryController.class,
        EventController.class,
        PromotionController.class,
        ReservationController.class,
        PaymentController.class,
        TicketController.class,
        RefundController.class
})
@AutoConfigureMockMvc(addFilters = false)
class EventProControllersTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private TicketCategoryService ticketCategoryService;

    @MockitoBean
    private EventService eventService;

    @MockitoBean
    private PromotionService promotionService;

    @MockitoBean
    private ReservationService reservationService;

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private TicketService ticketService;

    @MockitoBean
    private RefundService refundService;

    @Test
    void createClient_returnsCreatedAndUserPayload() throws Exception {
        when(userService.createClient(any()))
                .thenReturn(new UserResponse(1L, "Sara", "sara@eventpro.ma", "CLIENT", null, "+212600000000"));

        mockMvc.perform(post("/api/users/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sara",
                                  "email": "sara@eventpro.ma",
                                  "phone": "+212600000000"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.role").value("CLIENT"))
                .andExpect(jsonPath("$.email").value("sara@eventpro.ma"));
    }

    @Test
    void createClient_withInvalidPayload_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/users/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "",
                                  "email": "not-an-email"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    void listTicketCategories_returnsOk() throws Exception {
        when(ticketCategoryService.listAll())
                .thenReturn(List.of(new TicketCategoryResponse(1L, "VIP")));

        mockMvc.perform(get("/api/ticket-categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("VIP"));
    }

    @Test
    void publishEvent_returnsOk() throws Exception {
        Instant now = Instant.now();
        when(eventService.publish(10L)).thenReturn(new EventResponse(
                10L, "Tech Conf", "Desc", "Casablanca",
                now.plus(5, ChronoUnit.DAYS), now.plus(6, ChronoUnit.DAYS),
                now.plus(1, ChronoUnit.DAYS), now.plus(5, ChronoUnit.DAYS),
                EventStatus.PUBLISHED, 1L, "Org", "OrgCo", List.of()
        ));

        mockMvc.perform(post("/api/events/10/publish"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    void getPromotionByCode_whenMissing_returnsNotFound() throws Exception {
        when(promotionService.getByCode("UNKNOWN"))
                .thenThrow(new ResourceNotFoundException("Promotion not found with code: UNKNOWN"));

        mockMvc.perform(get("/api/promotions/UNKNOWN"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void createPromotion_returnsCreated() throws Exception {
        Instant now = Instant.now();
        when(promotionService.create(any())).thenReturn(new PromotionResponse(
                1L, "PROMO20", DiscountType.PERCENTAGE, new BigDecimal("20.00"),
                now, now.plus(7, ChronoUnit.DAYS), 100, 0, null
        ));

        mockMvc.perform(post("/api/promotions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "PROMO20",
                                  "discountType": "PERCENTAGE",
                                  "discountValue": 20.00,
                                  "startDate": "%s",
                                  "endDate": "%s",
                                  "usageLimit": 100
                                }
                                """.formatted(now.toString(), now.plus(7, ChronoUnit.DAYS).toString())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("PROMO20"));
    }

    @Test
    void createReservation_returnsCreated() throws Exception {
        Instant now = Instant.now();
        when(reservationService.create(any())).thenReturn(new ReservationResponse(
                5L, "RES-ABC123", now, now.plus(10, ChronoUnit.MINUTES),
                ReservationStatus.PENDING_PAYMENT,
                new BigDecimal("200.00"), BigDecimal.ZERO, new BigDecimal("200.00"),
                1L, null, List.of()
        ));

        mockMvc.perform(post("/api/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clientId": 1,
                                  "lines": [
                                    { "ticketCategoryPerEventId": 2, "quantity": 2 }
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reference").value("RES-ABC123"))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
    }

    @Test
    void processPayment_returnsCreatedWithTickets() throws Exception {
        Instant now = Instant.now();
        TicketResponse ticket = new TicketResponse(
                100L, "TKT-XYZ", now, null, TicketStatus.VALID, 1L, 2L, "VIP", 10L, "Tech Conf"
        );
        when(paymentService.processPayment(any())).thenReturn(new PaymentResponse(
                7L, "PAY-123", "idem-1", 5L, new BigDecimal("200.00"), now, PaymentStatus.SUCCESS, List.of(ticket)
        ));

        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "reservationId": 5,
                                  "amount": 200.00,
                                  "idempotencyKey": "idem-1"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.tickets[0].code").value("TKT-XYZ"));
    }

    @Test
    void checkInTicket_returnsOkAndWhenAlreadyUsed_returnsConflict() throws Exception {
        Instant now = Instant.now();
        when(ticketService.checkIn(any()))
                .thenReturn(new CheckInResponse("TKT-XYZ", TicketStatus.USED, now, 3L, "Tech Conf", "VIP"))
                .thenThrow(new TicketAlreadyUsedException("Ticket already used"));

        String payload = """
                {
                  "ticketCode": "TKT-XYZ",
                  "agentId": 3
                }
                """;

        mockMvc.perform(post("/api/tickets/check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("USED"));

        mockMvc.perform(post("/api/tickets/check-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict());
    }

    @Test
    void listTickets_withoutQueryParams_returnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/tickets"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void requestRefund_whenCutoffPassed_returnsConflict() throws Exception {
        when(refundService.requestRefund(any()))
                .thenThrow(new BusinessConflictException("Refund requests must be submitted at least 48 hours before the event starts"));

        mockMvc.perform(post("/api/refunds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "paymentId": 7,
                                  "clientId": 1,
                                  "reason": "Cannot attend"
                                }
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void requestRefund_returnsCreated() throws Exception {
        Instant now = Instant.now();
        when(refundService.requestRefund(any()))
                .thenReturn(new RefundResponse(1L, 7L, new BigDecimal("200.00"), "Cannot attend", now, RefundStatus.APPROVED));

        mockMvc.perform(post("/api/refunds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "paymentId": 7,
                                  "clientId": 1,
                                  "reason": "Cannot attend"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }
}
