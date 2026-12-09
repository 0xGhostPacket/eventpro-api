package com.eventpro.api.repository;

import com.eventpro.api.entity.Ticket;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    Optional<Ticket> findByCode(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Ticket t WHERE t.code = :code")
    Optional<Ticket> findByCodeForUpdate(@Param("code") String code);

    List<Ticket> findByReservationLineReservationId(Long reservationId);

    List<Ticket> findByReservationLineReservationClientId(Long clientId);
}
