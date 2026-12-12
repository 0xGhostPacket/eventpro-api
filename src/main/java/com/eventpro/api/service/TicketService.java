package com.eventpro.api.service;

import com.eventpro.api.dto.CheckInRequest;
import com.eventpro.api.dto.CheckInResponse;
import com.eventpro.api.dto.TicketResponse;
import com.eventpro.api.entity.ControlAgent;
import com.eventpro.api.entity.Reservation;
import com.eventpro.api.entity.Ticket;
import com.eventpro.api.entity.enums.EventStatus;
import com.eventpro.api.entity.enums.Role;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.ResourceNotFoundException;
import com.eventpro.api.mapper.TicketMapper;
import com.eventpro.api.repository.ControlAgentRepository;
import com.eventpro.api.repository.ReservationRepository;
import com.eventpro.api.repository.TicketRepository;
import com.eventpro.api.security.AuthenticatedUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TicketService {

    private final TicketRepository ticketRepository;
    private final ControlAgentRepository controlAgentRepository;
    private final ReservationRepository reservationRepository;
    private final TicketMapper ticketMapper;
    private final AuthenticatedUserProvider authenticatedUserProvider;

    @Transactional
    public CheckInResponse checkIn(CheckInRequest request) {
        Long effectiveAgentId = authenticatedUserProvider.getCurrentUser()
                .filter(u -> u.getRole() != Role.ADMIN)
                .map(u -> {
                    if (!request.agentId().equals(u.getId())) {
                        throw new AccessDeniedException("Agent ID does not match authenticated agent");
                    }
                    return u.getId();
                })
                .orElse(request.agentId());

        ControlAgent agent = controlAgentRepository.findById(effectiveAgentId)
                .orElseThrow(() -> new ResourceNotFoundException("Control agent not found with id: " + effectiveAgentId));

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
        assertTicketAccess(ticket);
        return ticketMapper.toResponse(ticket);
    }

    @Transactional(readOnly = true)
    public List<TicketResponse> listByClient(Long clientId) {
        authenticatedUserProvider.getCurrentUser().ifPresent(user -> {
            if (user.getRole() == Role.CLIENT && !clientId.equals(user.getId())) {
                throw new AccessDeniedException("Cannot view tickets belonging to another client");
            }
            if (user.getRole() == Role.ORGANISATEUR) {
                throw new AccessDeniedException("Organizers cannot list tickets by clientId");
            }
        });
        return ticketRepository.findByReservationLineReservationClientId(clientId).stream()
                .map(ticketMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TicketResponse> listByReservation(Long reservationId) {
        authenticatedUserProvider.getCurrentUser().ifPresent(user -> {
            if (user.getRole() == Role.ADMIN || user.getRole() == Role.AGENT) {
                return;
            }
            Reservation reservation = reservationRepository.findById(reservationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Reservation not found with id: " + reservationId));
            if (user.getRole() == Role.CLIENT && !reservation.getClient().getId().equals(user.getId())) {
                throw new AccessDeniedException("Cannot view tickets for another client's reservation");
            }
            if (user.getRole() == Role.ORGANISATEUR) {
                boolean ownsEvent = reservation.getLines().stream()
                        .anyMatch(l -> l.getTicketCategoryPerEvent().getEvent().getOrganizer().getId().equals(user.getId()));
                if (!ownsEvent) {
                    throw new AccessDeniedException("Cannot view tickets for an event you do not own");
                }
            }
        });
        return ticketRepository.findByReservationLineReservationId(reservationId).stream()
                .map(ticketMapper::toResponse)
                .toList();
    }

    private void assertTicketAccess(Ticket ticket) {
        authenticatedUserProvider.getCurrentUser().ifPresent(user -> {
            if (user.getRole() == Role.ADMIN || user.getRole() == Role.AGENT) {
                return;
            }
            if (user.getRole() == Role.CLIENT
                    && !ticket.getReservationLine().getReservation().getClient().getId().equals(user.getId())) {
                throw new AccessDeniedException("Cannot view a ticket belonging to another client");
            }
            if (user.getRole() == Role.ORGANISATEUR
                    && !ticket.getTicketCategoryPerEvent().getEvent().getOrganizer().getId().equals(user.getId())) {
                throw new AccessDeniedException("Cannot view a ticket for an event you do not own");
            }
        });
    }
}
