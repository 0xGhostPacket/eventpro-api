package com.eventpro.api.repository;

import com.eventpro.api.entity.TicketCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TicketCategoryRepository extends JpaRepository<TicketCategory, Long> {
    boolean existsByNameIgnoreCase(String name);
    Optional<TicketCategory> findByNameIgnoreCase(String name);
}
