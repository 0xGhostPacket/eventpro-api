package com.eventpro.api.service;

import com.eventpro.api.dto.CreateReservationRequest;
import com.eventpro.api.dto.ReservationLineRequest;
import com.eventpro.api.dto.ReservationResponse;
import com.eventpro.api.entity.Client;
import com.eventpro.api.entity.Event;
import com.eventpro.api.entity.Promotion;
import com.eventpro.api.entity.Reservation;
import com.eventpro.api.entity.ReservationLine;
import com.eventpro.api.entity.TicketCategoryPerEvent;
import com.eventpro.api.entity.enums.ReservationStatus;
import com.eventpro.api.entity.enums.Role;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.InvalidRequestException;
import com.eventpro.api.exception.ResourceNotFoundException;
import com.eventpro.api.mapper.ReservationMapper;
import com.eventpro.api.repository.ClientRepository;
import com.eventpro.api.repository.PromotionRepository;
import com.eventpro.api.repository.ReservationRepository;
import com.eventpro.api.repository.TicketCategoryPerEventRepository;
import com.eventpro.api.security.AuthenticatedUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReservationService {

    private static final List<ReservationStatus> QUOTA_COUNTED_STATUSES = List.of(
            ReservationStatus.PENDING_PAYMENT,
            ReservationStatus.CONFIRMED
    );

    private final ReservationRepository reservationRepository;
    private final ClientRepository clientRepository;
    private final TicketCategoryPerEventRepository ticketCategoryPerEventRepository;
    private final PromotionRepository promotionRepository;
    private final ReservationMapper reservationMapper;
    private final AuthenticatedUserProvider authenticatedUserProvider;

    @Value("${eventpro.reservation.expiration-minutes:10}")
    private long expirationMinutes;

    @Transactional
    public ReservationResponse create(CreateReservationRequest request) {
        authenticatedUserProvider.getCurrentUser().ifPresent(user -> {
            if (user.getRole() != Role.ADMIN && !request.clientId().equals(user.getId())) {
                throw new AccessDeniedException("Cannot create a reservation for another client");
            }
        });

        Client client = clientRepository.findById(request.clientId())
                .orElseThrow(() -> new ResourceNotFoundException("Client not found with id: " + request.clientId()));

        Map<Long, Integer> quantitiesByCategoryId = new LinkedHashMap<>();
        for (ReservationLineRequest line : request.lines()) {
            quantitiesByCategoryId.merge(line.ticketCategoryPerEventId(), line.quantity(), Integer::sum);
        }

        List<Long> sortedIds = quantitiesByCategoryId.keySet().stream().sorted().toList();
        List<TicketCategoryPerEvent> lockedCategories = ticketCategoryPerEventRepository
                .findAllByIdInOrderByIdAscForUpdate(sortedIds);

        if (lockedCategories.size() != sortedIds.size()) {
            throw new ResourceNotFoundException("One or more ticket categories were not found");
        }

        Map<Long, TicketCategoryPerEvent> categoryMap = lockedCategories.stream()
                .collect(Collectors.toMap(TicketCategoryPerEvent::getId, Function.identity()));

        long distinctEvents = lockedCategories.stream()
                .map(c -> c.getEvent().getId())
                .distinct()
                .count();
        if (distinctEvents != 1) {
            throw new InvalidRequestException("All reservation lines must belong to the same event");
        }

        Event event = lockedCategories.getFirst().getEvent();
        Instant now = Instant.now();
        if (!event.isSalesOpenAt(now)) {
            throw new BusinessConflictException("Ticket sales are not currently open for event " + event.getId());
        }

        BigDecimal subtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        Reservation reservation = Reservation.builder()
                .reference("RES-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase())
                .creationDate(now)
                .expirationDate(now.plus(expirationMinutes, ChronoUnit.MINUTES))
                .status(ReservationStatus.PENDING_PAYMENT)
                .client(client)
                .subtotalAmount(subtotal)
                .discountAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .totalAmount(subtotal)
                .build();

        for (Map.Entry<Long, Integer> entry : quantitiesByCategoryId.entrySet()) {
            TicketCategoryPerEvent category = categoryMap.get(entry.getKey());
            int qty = entry.getValue();

            int existingQty = reservationRepository.sumQuantityByClientAndCategoryAndStatuses(
                    client.getId(), category.getId(), QUOTA_COUNTED_STATUSES);
            if (existingQty + qty > category.getMaxQuotaPerClient()) {
                throw new BusinessConflictException(
                        "Client quota exceeded for category '" + category.getTicketCategory().getName()
                                + "': max " + category.getMaxQuotaPerClient() + ", already held " + existingQty);
            }

            category.reserve(qty);
            BigDecimal unitPrice = category.getNormalizedUnitPrice();
            BigDecimal lineSubtotal = unitPrice.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);
            subtotal = subtotal.add(lineSubtotal);

            reservation.addLine(ReservationLine.builder()
                    .quantity(qty)
                    .fixedUnitPrice(unitPrice)
                    .subtotal(lineSubtotal)
                    .ticketCategoryPerEvent(category)
                    .build());
        }

        BigDecimal discount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (request.promoCode() != null && !request.promoCode().isBlank()) {
            String normalizedCode = request.promoCode().trim();
            Promotion promotion = promotionRepository.findByCodeForUpdate(normalizedCode)
                    .orElseThrow(() -> new ResourceNotFoundException("Promotion not found with code: " + normalizedCode));
            promotion.validateEligibility(now, event.getOrganizer().getId());
            discount = promotion.calculateDiscount(subtotal);
            promotion.incrementUsage();
            reservation.setPromotion(promotion);
        }

        BigDecimal total = subtotal.subtract(discount).max(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        reservation.setSubtotalAmount(subtotal);
        reservation.setDiscountAmount(discount);
        reservation.setTotalAmount(total);

        Reservation saved = reservationRepository.save(reservation);
        return reservationMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public ReservationResponse getById(Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found with id: " + reservationId));
        assertOwnerOrAdmin(reservation);
        return reservationMapper.toResponse(reservation);
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> listByClient(Long clientId) {
        authenticatedUserProvider.getCurrentUser().ifPresent(user -> {
            if (user.getRole() != Role.ADMIN && !clientId.equals(user.getId())) {
                throw new AccessDeniedException("Cannot view reservations belonging to another client");
            }
        });
        if (!clientRepository.existsById(clientId)) {
            throw new ResourceNotFoundException("Client not found with id: " + clientId);
        }
        return reservationRepository.findByClientIdOrderByCreationDateDesc(clientId).stream()
                .map(reservationMapper::toResponse)
                .toList();
    }

    @Transactional
    public ReservationResponse cancel(Long reservationId, Long clientId) {
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found with id: " + reservationId));

        authenticatedUserProvider.getCurrentUser().ifPresentOrElse(
                user -> {
                    if (user.getRole() != Role.ADMIN && !reservation.getClient().getId().equals(user.getId())) {
                        throw new AccessDeniedException("Cannot cancel a reservation belonging to another client");
                    }
                },
                () -> {
                    if (!reservation.getClient().getId().equals(clientId)) {
                        throw new BusinessConflictException("Reservation does not belong to client " + clientId);
                    }
                }
        );
        if (reservation.getStatus() == ReservationStatus.CONFIRMED) {
            throw new BusinessConflictException("Confirmed reservations must be cancelled via a refund request");
        }

        releaseReservedStockAndPromotion(reservation);
        reservation.cancel();
        return reservationMapper.toResponse(reservationRepository.save(reservation));
    }

    @Transactional
    public void expireReservation(Long reservationId) {
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId).orElse(null);
        if (reservation == null
                || reservation.getStatus() != ReservationStatus.PENDING_PAYMENT
                || !reservation.isExpiredAt(Instant.now())) {
            return;
        }
        releaseReservedStockAndPromotion(reservation);
        reservation.expire();
        reservationRepository.save(reservation);
    }

    private void releaseReservedStockAndPromotion(Reservation reservation) {
        List<Long> categoryIds = reservation.getLines().stream()
                .map(l -> l.getTicketCategoryPerEvent().getId())
                .distinct()
                .sorted()
                .toList();

        Map<Long, TicketCategoryPerEvent> locked = ticketCategoryPerEventRepository
                .findAllByIdInOrderByIdAscForUpdate(categoryIds).stream()
                .collect(Collectors.toMap(TicketCategoryPerEvent::getId, Function.identity()));

        for (ReservationLine line : reservation.getLines()) {
            TicketCategoryPerEvent cat = locked.get(line.getTicketCategoryPerEvent().getId());
            if (cat != null) {
                cat.releaseReserved(line.getQuantity());
            }
        }

        if (reservation.getPromotion() != null) {
            promotionRepository.findByIdForUpdate(reservation.getPromotion().getId())
                    .ifPresent(Promotion::decrementUsage);
        }
    }

    private void assertOwnerOrAdmin(Reservation reservation) {
        authenticatedUserProvider.getCurrentUser().ifPresent(user -> {
            if (user.getRole() != Role.ADMIN && !reservation.getClient().getId().equals(user.getId())) {
                throw new AccessDeniedException("Cannot access a reservation belonging to another client");
            }
        });
    }
}
