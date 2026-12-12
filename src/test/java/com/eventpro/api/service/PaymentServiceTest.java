package com.eventpro.api.service;

import com.eventpro.api.dto.CreatePaymentRequest;
import com.eventpro.api.dto.PaymentResponse;
import com.eventpro.api.dto.TicketResponse;
import com.eventpro.api.entity.Client;
import com.eventpro.api.entity.Payment;
import com.eventpro.api.entity.Reservation;
import com.eventpro.api.entity.ReservationLine;
import com.eventpro.api.entity.Ticket;
import com.eventpro.api.entity.TicketCategory;
import com.eventpro.api.entity.TicketCategoryPerEvent;
import com.eventpro.api.entity.enums.PaymentStatus;
import com.eventpro.api.entity.enums.ReservationStatus;
import com.eventpro.api.entity.enums.TicketStatus;
import com.eventpro.api.exception.IdempotencyConflictException;
import com.eventpro.api.exception.InvalidRequestException;
import com.eventpro.api.exception.ReservationExpiredException;
import com.eventpro.api.mapper.PaymentMapper;
import com.eventpro.api.mapper.TicketMapper;
import com.eventpro.api.repository.PaymentRepository;
import com.eventpro.api.repository.ReservationRepository;
import com.eventpro.api.repository.TicketCategoryPerEventRepository;
import com.eventpro.api.repository.TicketRepository;
import com.eventpro.api.security.AuthenticatedUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private TicketCategoryPerEventRepository ticketCategoryPerEventRepository;

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private PaymentMapper paymentMapper;

    @Mock
    private TicketMapper ticketMapper;

    @Mock
    private AuthenticatedUserProvider authenticatedUserProvider;

    @InjectMocks
    private PaymentService paymentService;

    private Reservation pendingReservation;
    private TicketCategoryPerEvent category;

    @BeforeEach
    void setUp() {
        Instant now = Instant.now();
        category = TicketCategoryPerEvent.builder()
                .id(200L)
                .ticketCategory(TicketCategory.builder().id(1L).name("VIP").build())
                .unitPrice(new BigDecimal("100.00"))
                .totalQuantity(10)
                .reservedPlaces(2)
                .soldPlaces(0)
                .maxQuotaPerClient(5)
                .build();

        pendingReservation = Reservation.builder()
                .id(5L)
                .reference("RES-001")
                .creationDate(now.minus(2, ChronoUnit.MINUTES))
                .expirationDate(now.plus(8, ChronoUnit.MINUTES))
                .status(ReservationStatus.PENDING_PAYMENT)
                .client(Client.builder().id(1L).name("Sara").email("sara@eventpro.ma").build())
                .subtotalAmount(new BigDecimal("200.00"))
                .discountAmount(BigDecimal.ZERO)
                .totalAmount(new BigDecimal("200.00"))
                .build();

        pendingReservation.addLine(ReservationLine.builder()
                .id(10L)
                .quantity(2)
                .fixedUnitPrice(new BigDecimal("100.00"))
                .subtotal(new BigDecimal("200.00"))
                .ticketCategoryPerEvent(category)
                .build());
    }

    @Test
    void processPayment_validReservation_confirmsAndGeneratesTickets() {
        when(paymentRepository.findByIdempotencyKey("idem-1")).thenReturn(Optional.empty());
        when(reservationRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(pendingReservation));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            p.setId(99L);
            return p;
        });
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ticketCategoryPerEventRepository.findAllByIdInOrderByIdAscForUpdate(List.of(200L)))
                .thenReturn(List.of(category));
        when(ticketRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(ticketMapper.toResponse(any(Ticket.class))).thenAnswer(inv -> {
            Ticket t = inv.getArgument(0);
            return new TicketResponse(1L, t.getCode(), t.getIssueDate(), null, t.getStatus(), 10L, 200L, "VIP", 1L, "Event");
        });
        when(paymentMapper.toResponse(any(Payment.class), anyList())).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            List<TicketResponse> tickets = inv.getArgument(1);
            return new PaymentResponse(p.getId(), p.getReference(), p.getIdempotencyKey(), 5L,
                    p.getAmount(), p.getPaymentDate(), p.getStatus(), tickets);
        });

        PaymentResponse response = paymentService.processPayment(
                new CreatePaymentRequest(5L, new BigDecimal("200.00"), "idem-1")
        );

        assertThat(response.status()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(response.tickets()).hasSize(2);
        assertThat(pendingReservation.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);
        assertThat(category.getReservedPlaces()).isZero();
        assertThat(category.getSoldPlaces()).isEqualTo(2);
    }

    @Test
    void processPayment_sameIdempotencyKeySamePayload_replaysExistingPayment() {
        Payment existing = Payment.builder()
                .id(99L)
                .reference("PAY-123")
                .idempotencyKey("idem-1")
                .reservation(pendingReservation)
                .amount(new BigDecimal("200.00"))
                .paymentDate(Instant.now())
                .status(PaymentStatus.SUCCESS)
                .build();

        when(paymentRepository.findByIdempotencyKey("idem-1")).thenReturn(Optional.of(existing));
        when(ticketRepository.findByReservationLineReservationId(5L)).thenReturn(List.of());
        when(paymentMapper.toResponse(existing, List.of())).thenReturn(
                new PaymentResponse(99L, "PAY-123", "idem-1", 5L, new BigDecimal("200.00"),
                        existing.getPaymentDate(), PaymentStatus.SUCCESS, List.of())
        );

        PaymentResponse response = paymentService.processPayment(
                new CreatePaymentRequest(5L, new BigDecimal("200.00"), "idem-1")
        );

        assertThat(response.id()).isEqualTo(99L);
        verify(reservationRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void processPayment_sameIdempotencyKeyDifferentAmount_throwsIdempotencyConflict() {
        Payment existing = Payment.builder()
                .id(99L)
                .idempotencyKey("idem-1")
                .reservation(pendingReservation)
                .amount(new BigDecimal("200.00"))
                .status(PaymentStatus.SUCCESS)
                .build();

        when(paymentRepository.findByIdempotencyKey("idem-1")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> paymentService.processPayment(
                new CreatePaymentRequest(5L, new BigDecimal("150.00"), "idem-1")
        )).isInstanceOf(IdempotencyConflictException.class);
    }

    @Test
    void processPayment_expiredReservation_throwsReservationExpired() {
        pendingReservation.setExpirationDate(Instant.now().minus(1, ChronoUnit.MINUTES));
        when(paymentRepository.findByIdempotencyKey("idem-2")).thenReturn(Optional.empty());
        when(reservationRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(pendingReservation));

        assertThatThrownBy(() -> paymentService.processPayment(
                new CreatePaymentRequest(5L, new BigDecimal("200.00"), "idem-2")
        )).isInstanceOf(ReservationExpiredException.class);
    }

    @Test
    void processPayment_amountMismatch_throwsInvalidRequest() {
        when(paymentRepository.findByIdempotencyKey("idem-3")).thenReturn(Optional.empty());
        when(reservationRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(pendingReservation));

        assertThatThrownBy(() -> paymentService.processPayment(
                new CreatePaymentRequest(5L, new BigDecimal("100.00"), "idem-3")
        )).isInstanceOf(InvalidRequestException.class);
    }
}
