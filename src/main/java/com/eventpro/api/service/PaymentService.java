package com.eventpro.api.service;

import com.eventpro.api.dto.CreatePaymentRequest;
import com.eventpro.api.dto.PaymentResponse;
import com.eventpro.api.dto.TicketResponse;
import com.eventpro.api.entity.Payment;
import com.eventpro.api.entity.Reservation;
import com.eventpro.api.entity.ReservationLine;
import com.eventpro.api.entity.Ticket;
import com.eventpro.api.entity.TicketCategoryPerEvent;
import com.eventpro.api.entity.enums.ReservationStatus;
import com.eventpro.api.entity.enums.Role;
import com.eventpro.api.entity.enums.TicketStatus;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.IdempotencyConflictException;
import com.eventpro.api.exception.InvalidRequestException;
import com.eventpro.api.exception.ReservationExpiredException;
import com.eventpro.api.exception.ResourceNotFoundException;
import com.eventpro.api.mapper.PaymentMapper;
import com.eventpro.api.mapper.TicketMapper;
import com.eventpro.api.repository.PaymentRepository;
import com.eventpro.api.repository.ReservationRepository;
import com.eventpro.api.repository.TicketCategoryPerEventRepository;
import com.eventpro.api.repository.TicketRepository;
import com.eventpro.api.security.AuthenticatedUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final ReservationRepository reservationRepository;
    private final TicketCategoryPerEventRepository ticketCategoryPerEventRepository;
    private final TicketRepository ticketRepository;
    private final PaymentMapper paymentMapper;
    private final TicketMapper ticketMapper;
    private final AuthenticatedUserProvider authenticatedUserProvider;

    @Transactional
    public PaymentResponse processPayment(CreatePaymentRequest request) {
        String idempotencyKey = (request.idempotencyKey() != null && !request.idempotencyKey().isBlank())
                ? request.idempotencyKey().trim()
                : UUID.randomUUID().toString();

        BigDecimal normalizedAmount = request.amount().setScale(2, RoundingMode.HALF_UP);

        Optional<Payment> existingOpt = paymentRepository.findByIdempotencyKey(idempotencyKey);
        if (existingOpt.isPresent()) {
            Payment existing = existingOpt.get();
            assertReservationOwnerOrAdmin(existing.getReservation());
            if (!existing.getReservation().getId().equals(request.reservationId())
                    || existing.getAmount().compareTo(normalizedAmount) != 0) {
                throw new IdempotencyConflictException(
                        "Idempotency key '" + idempotencyKey + "' was already used for a different payment");
            }
            List<TicketResponse> existingTickets = ticketRepository
                    .findByReservationLineReservationId(existing.getReservation().getId()).stream()
                    .map(ticketMapper::toResponse)
                    .toList();
            return paymentMapper.toResponse(existing, existingTickets);
        }

        Reservation reservation = reservationRepository.findByIdForUpdate(request.reservationId())
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found with id: " + request.reservationId()));
        assertReservationOwnerOrAdmin(reservation);

        Instant now = Instant.now();
        if (reservation.getStatus() == ReservationStatus.EXPIRED
                || (reservation.getStatus() == ReservationStatus.PENDING_PAYMENT && reservation.isExpiredAt(now))) {
            throw new ReservationExpiredException("Reservation " + reservation.getId() + " has expired");
        }
        if (reservation.getStatus() != ReservationStatus.PENDING_PAYMENT) {
            throw new BusinessConflictException(
                    "Reservation " + reservation.getId() + " cannot be paid in status: " + reservation.getStatus());
        }
        if (normalizedAmount.compareTo(reservation.getTotalAmount()) != 0) {
            throw new InvalidRequestException(
                    "Payment amount (" + normalizedAmount + ") must match reservation total (" + reservation.getTotalAmount() + ")");
        }

        Payment payment = Payment.builder()
                .reference("PAY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase())
                .idempotencyKey(idempotencyKey)
                .reservation(reservation)
                .amount(reservation.getTotalAmount())
                .paymentDate(now)
                .build();
        payment.markSuccess();
        Payment savedPayment = paymentRepository.save(payment);

        reservation.confirm();
        reservationRepository.save(reservation);

        List<Long> categoryIds = reservation.getLines().stream()
                .map(l -> l.getTicketCategoryPerEvent().getId())
                .distinct()
                .sorted()
                .toList();
        Map<Long, TicketCategoryPerEvent> lockedCategories = ticketCategoryPerEventRepository
                .findAllByIdInOrderByIdAscForUpdate(categoryIds).stream()
                .collect(Collectors.toMap(TicketCategoryPerEvent::getId, Function.identity()));

        List<Ticket> generatedTickets = new ArrayList<>();
        for (ReservationLine line : reservation.getLines()) {
            TicketCategoryPerEvent category = lockedCategories.get(line.getTicketCategoryPerEvent().getId());
            category.confirmSale(line.getQuantity());

            for (int i = 0; i < line.getQuantity(); i++) {
                generatedTickets.add(Ticket.builder()
                        .code("TKT-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase())
                        .issueDate(now)
                        .status(TicketStatus.VALID)
                        .reservationLine(line)
                        .ticketCategoryPerEvent(category)
                        .build());
            }
        }
        List<Ticket> savedTickets = ticketRepository.saveAll(generatedTickets);
        List<TicketResponse> ticketResponses = savedTickets.stream()
                .map(ticketMapper::toResponse)
                .toList();

        return paymentMapper.toResponse(savedPayment, ticketResponses);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getById(Long paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found with id: " + paymentId));
        assertReservationOwnerOrAdmin(payment.getReservation());
        List<TicketResponse> tickets = ticketRepository
                .findByReservationLineReservationId(payment.getReservation().getId()).stream()
                .map(ticketMapper::toResponse)
                .toList();
        return paymentMapper.toResponse(payment, tickets);
    }

    private void assertReservationOwnerOrAdmin(Reservation reservation) {
        authenticatedUserProvider.getCurrentUser().ifPresent(user -> {
            if (user.getRole() != Role.ADMIN && !reservation.getClient().getId().equals(user.getId())) {
                throw new AccessDeniedException("Cannot access payment for another client's reservation");
            }
        });
    }
}
