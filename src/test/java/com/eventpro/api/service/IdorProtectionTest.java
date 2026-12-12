package com.eventpro.api.service;

import com.eventpro.api.dto.CreatePaymentRequest;
import com.eventpro.api.dto.CreateRefundRequest;
import com.eventpro.api.dto.CreateReservationRequest;
import com.eventpro.api.dto.EventResponse;
import com.eventpro.api.dto.ReservationLineRequest;
import com.eventpro.api.dto.ReservationResponse;
import com.eventpro.api.dto.UpdateEventRequest;
import com.eventpro.api.entity.Client;
import com.eventpro.api.entity.Event;
import com.eventpro.api.entity.Organizer;
import com.eventpro.api.entity.Payment;
import com.eventpro.api.entity.Reservation;
import com.eventpro.api.entity.enums.EventStatus;
import com.eventpro.api.entity.enums.PaymentStatus;
import com.eventpro.api.entity.enums.ReservationStatus;
import com.eventpro.api.entity.enums.Role;
import com.eventpro.api.mapper.EventMapper;
import com.eventpro.api.mapper.PaymentMapper;
import com.eventpro.api.mapper.RefundMapper;
import com.eventpro.api.mapper.ReservationMapper;
import com.eventpro.api.mapper.TicketMapper;
import com.eventpro.api.repository.ClientRepository;
import com.eventpro.api.repository.EventRepository;
import com.eventpro.api.repository.OrganizerRepository;
import com.eventpro.api.repository.PaymentRepository;
import com.eventpro.api.repository.PromotionRepository;
import com.eventpro.api.repository.RefundRepository;
import com.eventpro.api.repository.ReservationRepository;
import com.eventpro.api.repository.TicketCategoryPerEventRepository;
import com.eventpro.api.repository.TicketCategoryRepository;
import com.eventpro.api.repository.TicketRepository;
import com.eventpro.api.security.AuthenticatedUserProvider;
import com.eventpro.api.security.EventProUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdorProtectionTest {

    @Mock private ReservationRepository reservationRepository;
    @Mock private ClientRepository clientRepository;
    @Mock private TicketCategoryPerEventRepository ticketCategoryPerEventRepository;
    @Mock private PromotionRepository promotionRepository;
    @Mock private ReservationMapper reservationMapper;

    @Mock private EventRepository eventRepository;
    @Mock private OrganizerRepository organizerRepository;
    @Mock private TicketCategoryRepository ticketCategoryRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private RefundRepository refundRepository;
    @Mock private TicketRepository ticketRepository;
    @Mock private EventMapper eventMapper;
    @Mock private PaymentMapper paymentMapper;
    @Mock private TicketMapper ticketMapper;
    @Mock private RefundMapper refundMapper;

    private AuthenticatedUserProvider authenticatedUserProvider;
    private ReservationService reservationService;
    private EventService eventService;
    private PaymentService paymentService;
    private RefundService refundService;

    @BeforeEach
    void setUp() {
        authenticatedUserProvider = new AuthenticatedUserProvider();
        reservationService = new ReservationService(
                reservationRepository, clientRepository, ticketCategoryPerEventRepository,
                promotionRepository, reservationMapper, authenticatedUserProvider
        );
        eventService = new EventService(
                eventRepository, organizerRepository, ticketCategoryRepository, ticketCategoryPerEventRepository,
                reservationRepository, paymentRepository, refundRepository, ticketRepository,
                eventMapper, authenticatedUserProvider
        );
        paymentService = new PaymentService(
                paymentRepository, reservationRepository, ticketCategoryPerEventRepository,
                ticketRepository, paymentMapper, ticketMapper, authenticatedUserProvider
        );
        refundService = new RefundService(
                refundRepository, paymentRepository, reservationRepository,
                ticketCategoryPerEventRepository, ticketRepository, promotionRepository,
                refundMapper, authenticatedUserProvider
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(Long id, Role role) {
        EventProUserDetails user = new EventProUserDetails(id, "user" + id + "@ep.ma", "", role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities())
        );
    }

    @Test
    void client_cannotViewOrCancelAnotherClientsReservation() {
        Client owner = Client.builder().id(2L).name("Owner").email("owner@ep.ma").phone("+2126").build();
        Reservation otherReservation = Reservation.builder()
                .id(10L)
                .status(ReservationStatus.PENDING_PAYMENT)
                .client(owner)
                .build();

        authenticateAs(1L, Role.CLIENT);
        when(reservationRepository.findById(10L)).thenReturn(Optional.of(otherReservation));
        when(reservationRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(otherReservation));

        assertThatThrownBy(() -> reservationService.getById(10L))
                .isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> reservationService.listByClient(2L))
                .isInstanceOf(AccessDeniedException.class);

        // Even if client 1 passes clientId=2 in query param, JWT identity blocks it
        assertThatThrownBy(() -> reservationService.cancel(10L, 2L))
                .isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> reservationService.create(
                new CreateReservationRequest(2L, List.of(new ReservationLineRequest(1L, 1)), null)
        )).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void client_cannotPayOrRefundAnotherClientsReservation() {
        Client owner = Client.builder().id(2L).name("Owner").email("owner@ep.ma").phone("+2126").build();
        Reservation otherReservation = Reservation.builder()
                .id(10L)
                .status(ReservationStatus.PENDING_PAYMENT)
                .client(owner)
                .totalAmount(new BigDecimal("100.00"))
                .build();
        Payment payment = Payment.builder()
                .id(7L)
                .reservation(otherReservation)
                .amount(new BigDecimal("100.00"))
                .status(PaymentStatus.SUCCESS)
                .build();

        authenticateAs(1L, Role.CLIENT);
        when(reservationRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(otherReservation));
        when(paymentRepository.findById(7L)).thenReturn(Optional.of(payment));

        assertThatThrownBy(() -> paymentService.processPayment(
                new CreatePaymentRequest(10L, new BigDecimal("100.00"), "k1")
        )).isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> refundService.requestRefund(
                new CreateRefundRequest(7L, 2L, "Unauthorized")
        )).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void organizer_cannotModifyOrPublishOrCancelAnotherOrganizersEvent() {
        Instant now = Instant.now();
        Organizer otherOrg = Organizer.builder().id(20L).name("Other").email("other@ep.ma").organizationName("Other").build();
        Event otherEvent = Event.builder()
                .id(50L)
                .title("Other Event")
                .status(EventStatus.DRAFT)
                .organizer(otherOrg)
                .build();

        authenticateAs(10L, Role.ORGANISATEUR);
        when(eventRepository.findById(50L)).thenReturn(Optional.of(otherEvent));

        assertThatThrownBy(() -> eventService.publish(50L))
                .isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> eventService.cancel(50L))
                .isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> eventService.update(50L, new UpdateEventRequest(
                10L, "Hacked", "Desc", "Casa",
                now.plus(5, ChronoUnit.DAYS), now.plus(6, ChronoUnit.DAYS),
                now.plus(1, ChronoUnit.DAYS), now.plus(4, ChronoUnit.DAYS)
        ))).isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> eventService.getById(50L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void admin_canAccessAnyClientsReservationAndAnyOrganizersEvent() {
        Client owner = Client.builder().id(2L).name("Owner").email("owner@ep.ma").phone("+2126").build();
        Reservation reservation = Reservation.builder()
                .id(10L)
                .reference("RES-10")
                .status(ReservationStatus.PENDING_PAYMENT)
                .client(owner)
                .build();

        Organizer org = Organizer.builder().id(20L).name("Org").email("org@ep.ma").organizationName("OrgCo").build();
        Event event = Event.builder()
                .id(50L)
                .title("Org Event")
                .status(EventStatus.DRAFT)
                .organizer(org)
                .build();

        authenticateAs(99L, Role.ADMIN);
        when(reservationRepository.findById(10L)).thenReturn(Optional.of(reservation));
        when(reservationMapper.toResponse(reservation)).thenReturn(
                new ReservationResponse(10L, "RES-10", null, null, ReservationStatus.PENDING_PAYMENT,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 2L, null, List.of())
        );
        when(eventRepository.findById(50L)).thenReturn(Optional.of(event));
        when(eventMapper.toResponse(event)).thenReturn(
                new EventResponse(50L, "Org Event", null, null, null, null, null, null,
                        EventStatus.DRAFT, 20L, "Org", "OrgCo", List.of())
        );

        ReservationResponse resResp = reservationService.getById(10L);
        EventResponse evResp = eventService.getById(50L);

        assertThat(resResp.id()).isEqualTo(10L);
        assertThat(evResp.id()).isEqualTo(50L);
    }
}
