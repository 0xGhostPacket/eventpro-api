package com.eventpro.api.service;

import com.eventpro.api.dto.CreateRefundRequest;
import com.eventpro.api.dto.RefundResponse;
import com.eventpro.api.entity.Client;
import com.eventpro.api.entity.Event;
import com.eventpro.api.entity.Payment;
import com.eventpro.api.entity.Refund;
import com.eventpro.api.entity.Reservation;
import com.eventpro.api.entity.ReservationLine;
import com.eventpro.api.entity.Ticket;
import com.eventpro.api.entity.TicketCategoryPerEvent;
import com.eventpro.api.entity.enums.PaymentStatus;
import com.eventpro.api.entity.enums.RefundStatus;
import com.eventpro.api.entity.enums.ReservationStatus;
import com.eventpro.api.entity.enums.TicketStatus;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.mapper.RefundMapper;
import com.eventpro.api.repository.PaymentRepository;
import com.eventpro.api.repository.PromotionRepository;
import com.eventpro.api.repository.RefundRepository;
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
import org.springframework.test.util.ReflectionTestUtils;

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
class RefundServiceTest {

    @Mock
    private RefundRepository refundRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private TicketCategoryPerEventRepository ticketCategoryPerEventRepository;

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private PromotionRepository promotionRepository;

    @Mock
    private RefundMapper refundMapper;

    @Mock
    private AuthenticatedUserProvider authenticatedUserProvider;

    @InjectMocks
    private RefundService refundService;

    private Event event;
    private TicketCategoryPerEvent category;
    private Reservation confirmedReservation;
    private Payment payment;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(refundService, "cutoffHours", 48L);

        Instant now = Instant.now();
        event = Event.builder()
                .id(10L)
                .startDate(now.plus(72, ChronoUnit.HOURS))
                .build();

        category = TicketCategoryPerEvent.builder()
                .id(200L)
                .event(event)
                .unitPrice(new BigDecimal("150.00"))
                .totalQuantity(20)
                .reservedPlaces(0)
                .soldPlaces(2)
                .maxQuotaPerClient(5)
                .build();

        confirmedReservation = Reservation.builder()
                .id(5L)
                .status(ReservationStatus.CONFIRMED)
                .client(Client.builder().id(1L).name("Sara").email("sara@eventpro.ma").build())
                .totalAmount(new BigDecimal("300.00"))
                .build();

        confirmedReservation.addLine(ReservationLine.builder()
                .id(10L)
                .quantity(2)
                .fixedUnitPrice(new BigDecimal("150.00"))
                .subtotal(new BigDecimal("300.00"))
                .ticketCategoryPerEvent(category)
                .build());

        payment = Payment.builder()
                .id(7L)
                .reservation(confirmedReservation)
                .amount(new BigDecimal("300.00"))
                .status(PaymentStatus.SUCCESS)
                .build();
    }

    @Test
    void requestRefund_moreThan48HoursBeforeEvent_approvesRefundAndReleasesStock() {
        Ticket ticket1 = Ticket.builder().id(1L).code("TKT-1").status(TicketStatus.VALID).build();
        Ticket ticket2 = Ticket.builder().id(2L).code("TKT-2").status(TicketStatus.VALID).build();

        when(paymentRepository.findById(7L)).thenReturn(Optional.of(payment));
        when(reservationRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(confirmedReservation));
        when(ticketRepository.findByReservationLineReservationId(5L)).thenReturn(List.of(ticket1, ticket2));
        when(ticketCategoryPerEventRepository.findAllByIdInOrderByIdAscForUpdate(List.of(200L)))
                .thenReturn(List.of(category));
        when(refundRepository.save(any(Refund.class))).thenAnswer(inv -> {
            Refund r = inv.getArgument(0);
            r.setId(1L);
            return r;
        });
        when(refundMapper.toResponse(any(Refund.class))).thenAnswer(inv -> {
            Refund r = inv.getArgument(0);
            return new RefundResponse(r.getId(), 7L, r.getAmount(), r.getReason(), r.getRequestDate(), r.getStatus());
        });

        RefundResponse response = refundService.requestRefund(new CreateRefundRequest(7L, 1L, "Change of plans"));

        assertThat(response.status()).isEqualTo(RefundStatus.APPROVED);
        assertThat(response.amount()).isEqualByComparingTo("300.00");
        assertThat(confirmedReservation.getStatus()).isEqualTo(ReservationStatus.REFUNDED);
        assertThat(category.getSoldPlaces()).isZero();
        assertThat(ticket1.getStatus()).isEqualTo(TicketStatus.CANCELLED);
        assertThat(ticket2.getStatus()).isEqualTo(TicketStatus.CANCELLED);
    }

    @Test
    void requestRefund_lessThan48HoursBeforeEvent_throwsBusinessConflict() {
        event.setStartDate(Instant.now().plus(24, ChronoUnit.HOURS));
        when(paymentRepository.findById(7L)).thenReturn(Optional.of(payment));
        when(reservationRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(confirmedReservation));

        assertThatThrownBy(() -> refundService.requestRefund(new CreateRefundRequest(7L, 1L, "Too late")))
                .isInstanceOf(BusinessConflictException.class)
                .hasMessageContaining("48 hours");
    }

    @Test
    void requestRefund_whenTicketAlreadyUsed_throwsBusinessConflict() {
        Ticket usedTicket = Ticket.builder().id(1L).code("TKT-1").status(TicketStatus.USED).build();
        when(paymentRepository.findById(7L)).thenReturn(Optional.of(payment));
        when(reservationRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(confirmedReservation));
        when(ticketRepository.findByReservationLineReservationId(5L)).thenReturn(List.of(usedTicket));

        assertThatThrownBy(() -> refundService.requestRefund(new CreateRefundRequest(7L, 1L, "Used")))
                .isInstanceOf(BusinessConflictException.class)
                .hasMessageContaining("already used");
    }
}
