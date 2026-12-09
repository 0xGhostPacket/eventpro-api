package com.eventpro.api.service;

import com.eventpro.api.dto.CheckInRequest;
import com.eventpro.api.dto.CheckInResponse;
import com.eventpro.api.dto.TicketResponse;
import com.eventpro.api.entity.ControlAgent;
import com.eventpro.api.entity.Ticket;
import com.eventpro.api.entity.enums.EventStatus;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.ResourceNotFoundException;
import com.eventpro.api.mapper.TicketMapper;
import com.eventpro.api.repository.ControlAgentRepository;
import com.eventpro.api.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TicketService {

    private final TicketRepository ticketRepository;
    private final ControlAgentRepository controlAgentRepository;
    private final TicketMapper ticketMapper;

    @Transactional
    public CheckInResponse checkIn(CheckInRequest request) {
        ControlAgent agent = controlAgentRepository.findById(request.agentId())
                .orElseThrow(() -> new ResourceNotFoundException("Control agent not found with id: " + request.agentId()));

        String normalizedCode = request.ticketCode().trim();
        Ticket ticket = ticketRepository.findByCodeForUpdate(normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with code: " + normalizedCode));

        if (ticket.getTicketCategoryPerEvent().getEvent().getStatus() == EventStatus.CANCELLED) {
            throw new BusinessConflictException("Cannot check in ticket for a cancelled event");
        }

        Instant now = Instant.now();
        ticket.use(now);
        ticketRepository.save(ticket);

        return new CheckInResponse(
                ticket.getCode(),
                ticket.getStatus(),
                ticket.getControlDate(),
                agent.getId(),
                ticket.getTicketCategoryPerEvent().getEvent().getTitle(),
                ticket.getTicketCategoryPerEvent().getTicketCategory().getName()
        );
    }

    @Transactional(readOnly = true)
    public TicketResponse getByCode(String code) {
        Ticket ticket = ticketRepository.findByCode(code.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with code: " + code));
        return ticketMapper.toResponse(ticket);
    }

    @Transactional(readOnly = true)
    public List<TicketResponse> listByClient(Long clientId) {
        return ticketRepository.findByReservationLineReservationClientId(clientId).stream()
                .map(ticketMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TicketResponse> listByReservation(Long reservationId) {
        return ticketRepository.findByReservationLineReservationId(reservationId).stream()
                .map(ticketMapper::toResponse)
                .toList();
    }
}
