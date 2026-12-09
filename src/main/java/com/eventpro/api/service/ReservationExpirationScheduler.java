package com.eventpro.api.service;

import com.eventpro.api.entity.enums.ReservationStatus;
import com.eventpro.api.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReservationExpirationScheduler {

    private final ReservationRepository reservationRepository;
    private final ReservationService reservationService;

    @Scheduled(fixedDelayString = "${eventpro.reservation.expiration-check-rate-ms:30000}")
    public void expireOverdueReservations() {
        List<Long> expiredIds = reservationRepository.findExpiredReservationIds(
                ReservationStatus.PENDING_PAYMENT, Instant.now());

        if (expiredIds.isEmpty()) {
            return;
        }

        log.info("Expiring {} overdue reservation(s)", expiredIds.size());
        for (Long id : expiredIds) {
            try {
                reservationService.expireReservation(id);
            } catch (Exception ex) {
                log.warn("Failed to expire reservation {}: {}", id, ex.getMessage());
            }
        }
    }
}
