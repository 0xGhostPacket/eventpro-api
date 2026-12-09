package com.eventpro.api.service;

import com.eventpro.api.dto.CreateTicketCategoryRequest;
import com.eventpro.api.dto.TicketCategoryResponse;
import com.eventpro.api.entity.TicketCategory;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.mapper.EventMapper;
import com.eventpro.api.repository.TicketCategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TicketCategoryService {

    private final TicketCategoryRepository ticketCategoryRepository;
    private final EventMapper eventMapper;

    @Transactional
    public TicketCategoryResponse create(CreateTicketCategoryRequest request) {
        if (ticketCategoryRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw new BusinessConflictException("Ticket category already exists: " + request.name());
        }
        TicketCategory category = ticketCategoryRepository.save(
                TicketCategory.builder().name(request.name().trim()).build()
        );
        return eventMapper.toTicketCategoryResponse(category);
    }

    @Transactional(readOnly = true)
    public List<TicketCategoryResponse> listAll() {
        return ticketCategoryRepository.findAll().stream()
                .map(eventMapper::toTicketCategoryResponse)
                .toList();
    }
}
