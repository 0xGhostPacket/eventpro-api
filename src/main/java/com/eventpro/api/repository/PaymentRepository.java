package com.eventpro.api.repository;

import com.eventpro.api.entity.Payment;
import com.eventpro.api.entity.enums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    Optional<Payment> findByReservationIdAndStatus(Long reservationId, PaymentStatus status);
}
