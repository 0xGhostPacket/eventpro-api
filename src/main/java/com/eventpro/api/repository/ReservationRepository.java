package com.eventpro.api.repository;

import com.eventpro.api.entity.Reservation;
import com.eventpro.api.entity.enums.ReservationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Reservation r WHERE r.id = :id")
    Optional<Reservation> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT COALESCE(SUM(rl.quantity), 0)
            FROM ReservationLine rl
            JOIN rl.reservation r
            WHERE r.client.id = :clientId
              AND rl.ticketCategoryPerEvent.id = :categoryPerEventId
              AND r.status IN :statuses
            """)
    int sumQuantityByClientAndCategoryAndStatuses(
            @Param("clientId") Long clientId,
            @Param("categoryPerEventId") Long categoryPerEventId,
            @Param("statuses") List<ReservationStatus> statuses
    );

    @Query("SELECT r.id FROM Reservation r WHERE r.status = :status AND r.expirationDate < :now")
    List<Long> findExpiredReservationIds(
            @Param("status") ReservationStatus status,
            @Param("now") Instant now
    );

    @Query("""
            SELECT DISTINCT r
            FROM Reservation r
            JOIN r.lines l
            WHERE l.ticketCategoryPerEvent.event.id = :eventId
              AND r.status = :status
            """)
    List<Reservation> findDistinctByEventIdAndStatus(
            @Param("eventId") Long eventId,
            @Param("status") ReservationStatus status
    );

    List<Reservation> findByClientIdOrderByCreationDateDesc(Long clientId);
}
