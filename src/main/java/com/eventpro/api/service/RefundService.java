package com.eventpro.api.service;

import com.eventpro.api.dto.CreateRefundRequest;
import com.eventpro.api.dto.RefundResponse;
import com.eventpro.api.entity.Event;
import com.eventpro.api.entity.Payment;
import com.eventpro.api.entity.Promotion;
import com.eventpro.api.entity.Refund;
import com.eventpro.api.entity.Reservation;
import com.eventpro.api.entity.ReservationLine;
import com.eventpro.api.entity.Ticket;
import com.eventpro.api.entity.TicketCategoryPerEvent;
import com.eventpro.api.entity.enums.PaymentStatus;
import com.eventpro.api.entity.enums.RefundStatus;
import com.eventpro.api.entity.enums.ReservationStatus;
import com.eventpro.api.entity.enums.Role;
import com.eventpro.api.entity.enums.TicketStatus;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.ResourceNotFoundException;
import com.eventpro.api.mapper.RefundMapper;
import com.eventpro.api.repository.PaymentRepository;
import com.eventpro.api.repository.PromotionRepository;
import com.eventpro.api.repository.RefundRepository;
import com.eventpro.api.repository.ReservationRepository;
import com.eventpro.api.repository.TicketCategoryPerEventRepository;
import com.eventpro.api.repository.TicketRepository;
import com.eventpro.api.security.AuthenticatedUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RefundService {

    private final RefundRepository refundRepository;
    private final PaymentRepository paymentRepository;
    private final ReservationRepository reservationRepository;
    private final TicketCategoryPerEventRepository ticketCategoryPerEventRepository;
    private final TicketRepository ticketRepository;
    private final PromotionRepository promotionRepository;
    private final RefundMapper refundMapper;
    private final AuthenticatedUserProvider authenticatedUserProvider;

    @Value("${eventpro.refund.cutoff-hours:48}")
    private long cutoffHours;

    @Transactional
    public RefundResponse requestRefund(CreateRefundRequest request) {
        Payment payment = paymentRepository.findById(request.paymentId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found with id: " + request.paymentId()));

        if (payment.getStatus() != PaymentStatus.SUCCESS) {
            throw new BusinessConflictException("Only successful payments can be refunded");
        }

        Reservation reservation = reservationRepository.findByIdForUpdate(payment.getReservation().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));

        authenticatedUserProvider.getCurrentUser().ifPresentOrElse(
                user -> {
                    if (user.getRole() != Role.ADMIN && !reservation.getClient().getId().equals(user.getId())) {
                        throw new AccessDeniedException("Cannot refund another client's reservation");
                    }
                },
                () -> {
                    if (!reservation.getClient().getId().equals(request.clientId())) {
                        throw new BusinessConflictException("Client " + request.clientId() + " is not authorized to refund this payment");
                    }
                }
        );
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new BusinessConflictException(
                    "Reservation cannot be refunded in status: " + reservation.getStatus());
        }

        Event event = reservation.getLines().getFirst().getTicketCategoryPerEvent().getEvent();
        Instant now = Instant.now();
        Instant cutoff = event.getStartDate().minus(cutoffHours, ChronoUnit.HOURS);
        if (!now.isBefore(cutoff)) {
            throw new BusinessConflictException(
                    "Refund requests must be submitted at least " + cutoffHours + " hours before the event starts");
        }

        List<Ticket> tickets = ticketRepository.findByReservationLineReservationId(reservation.getId());
        boolean anyUsed = tickets.stream().anyMatch(t -> t.getStatus() == TicketStatus.USED);
        if (anyUsed) {
            throw new BusinessConflictException("Cannot refund a reservation with already used tickets");
        }

        reservation.refund();
        reservationRepository.save(reservation);

        List<Long> categoryIds = reservation.getLines().stream()
                .map(l -> l.getTicketCategoryPerEvent().getId())
                .distinct()
                .sorted()
                .toList();
        Map<Long, TicketCategoryPerEvent> lockedCategories = ticketCategoryPerEventRepository
                .findAllByIdInOrderByIdAscForUpdate(categoryIds).stream()
                .collect(Collectors.toMap(TicketCategoryPerEvent::getId, Function.identity()));

        for (ReservationLine line : reservation.getLines()) {
            TicketCategoryPerEvent category = lockedCategories.get(line.getTicketCategoryPerEvent().getId());
            category.releaseSold(line.getQuantity());
        }

        tickets.forEach(Ticket::cancel);
        ticketRepository.saveAll(tickets);

        if (reservation.getPromotion() != null) {
            promotionRepository.findByIdForUpdate(reservation.getPromotion().getId())
                    .ifPresent(Promotion::decrementUsage);
        }

        Refund refund = Refund.builder()
                .payment(payment)
                .amount(payment.getAmount())
                .reason(request.reason().trim())
                .requestDate(now)
                .status(RefundStatus.APPROVED)
                .build();

        return refundMapper.toResponse(refundRepository.save(refund));
    }

    @Transactional(readOnly = true)
    public RefundResponse getById(Long refundId) {
        Refund refund = refundRepository.findById(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund not found with id: " + refundId));
        authenticatedUserProvider.getCurrentUser().ifPresent(user -> {
            if (user.getRole() != Role.ADMIN
                    && !refund.getPayment().getReservation().getClient().getId().equals(user.getId())) {
                throw new AccessDeniedException("Cannot access another client's refund");
            }
        });
        return refundMapper.toResponse(refund);
    }

    @Transactional(readOnly = true)
    public List<RefundResponse> listByClient(Long clientId) {
        authenticatedUserProvider.getCurrentUser().ifPresent(user -> {
            if (user.getRole() != Role.ADMIN && !clientId.equals(user.getId())) {
                throw new AccessDeniedException("Cannot view another client's refunds");
            }
        });
        return refundRepository.findByPaymentReservationClientId(clientId).stream()
                .map(refundMapper::toResponse)
                .toList();
    }
}
