package com.eventpro.api.repository;

import com.eventpro.api.entity.TicketCategoryPerEvent;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TicketCategoryPerEventRepository extends JpaRepository<TicketCategoryPerEvent, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TicketCategoryPerEvent t WHERE t.id IN :ids ORDER BY t.id ASC")
    List<TicketCategoryPerEvent> findAllByIdInOrderByIdAscForUpdate(@Param("ids") List<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TicketCategoryPerEvent t WHERE t.id = :id")
    Optional<TicketCategoryPerEvent> findByIdForUpdate(@Param("id") Long id);

    List<TicketCategoryPerEvent> findByEventId(Long eventId);

    boolean existsByEventIdAndTicketCategoryId(Long eventId, Long ticketCategoryId);
}
