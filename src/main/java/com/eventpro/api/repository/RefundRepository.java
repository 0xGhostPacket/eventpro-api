package com.eventpro.api.repository;

import com.eventpro.api.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RefundRepository extends JpaRepository<Refund, Long> {
    List<Refund> findByPaymentReservationClientId(Long clientId);
}
