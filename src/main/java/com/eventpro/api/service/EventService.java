package com.eventpro.api.service;

import com.eventpro.api.dto.AddEventCategoryRequest;
import com.eventpro.api.dto.CreateEventRequest;
import com.eventpro.api.dto.EventCategoryResponse;
import com.eventpro.api.dto.EventResponse;
import com.eventpro.api.dto.UpdateEventRequest;
import com.eventpro.api.entity.Event;
import com.eventpro.api.entity.Organizer;
import com.eventpro.api.entity.Payment;
import com.eventpro.api.entity.Refund;
import com.eventpro.api.entity.Reservation;
import com.eventpro.api.entity.ReservationLine;
import com.eventpro.api.entity.Ticket;
import com.eventpro.api.entity.TicketCategory;
import com.eventpro.api.entity.TicketCategoryPerEvent;
import com.eventpro.api.entity.enums.EventStatus;
import com.eventpro.api.entity.enums.PaymentStatus;
import com.eventpro.api.entity.enums.RefundStatus;
import com.eventpro.api.entity.enums.ReservationStatus;
import com.eventpro.api.entity.enums.Role;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.ResourceNotFoundException;
import com.eventpro.api.mapper.EventMapper;
import com.eventpro.api.repository.EventRepository;
import com.eventpro.api.repository.OrganizerRepository;
import com.eventpro.api.repository.PaymentRepository;
import com.eventpro.api.repository.RefundRepository;
import com.eventpro.api.repository.ReservationRepository;
import com.eventpro.api.repository.TicketCategoryPerEventRepository;
import com.eventpro.api.repository.TicketCategoryRepository;
import com.eventpro.api.repository.TicketRepository;
import com.eventpro.api.security.AuthenticatedUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EventService {

    private final EventRepository eventRepository;
    private final OrganizerRepository organizerRepository;
    private final TicketCategoryRepository ticketCategoryRepository;
    private final TicketCategoryPerEventRepository ticketCategoryPerEventRepository;
    private final ReservationRepository reservationRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final TicketRepository ticketRepository;
    private final EventMapper eventMapper;
    private final AuthenticatedUserProvider authenticatedUserProvider;

    @Transactional
    public EventResponse create(CreateEventRequest request) {
        authenticatedUserProvider.getCurrentUser().ifPresent(user -> {
            if (user.getRole() != Role.ADMIN && !request.organizerId().equals(user.getId())) {
                throw new AccessDeniedException("Cannot create an event for another organizer");
            }
        });

        Organizer organizer = organizerRepository.findById(request.organizerId())
                .orElseThrow(() -> new ResourceNotFoundException("Organizer not found with id: " + request.organizerId()));

        Event event = Event.builder()
                .title(request.title())
                .description(request.description())
                .location(request.location())
                .startDate(request.startDate())
                .endDate(request.endDate())
                .salesOpeningDate(request.salesOpeningDate())
                .salesClosingDate(request.salesClosingDate())
                .status(EventStatus.DRAFT)
                .organizer(organizer)
                .build();
        event.validateChronologicalDates();

        return eventMapper.toResponse(eventRepository.save(event));
    }

    @Transactional
    public EventResponse update(Long eventId, UpdateEventRequest request) {
        Event event = findEventOrThrow(eventId);
        assertEventOwnerOrAdmin(event);
        if (event.getStatus() != EventStatus.DRAFT) {
            throw new BusinessConflictException("Only DRAFT events can be updated");
        }

        event.setTitle(request.title());
        event.setDescription(request.description());
        event.setLocation(request.location());
        event.setStartDate(request.startDate());
        event.setEndDate(request.endDate());
        event.setSalesOpeningDate(request.salesOpeningDate());
        event.setSalesClosingDate(request.salesClosingDate());
        event.validateChronologicalDates();

        return eventMapper.toResponse(eventRepository.save(event));
    }

    @Transactional
    public EventCategoryResponse addCategory(Long eventId, AddEventCategoryRequest request) {
        Event event = findEventOrThrow(eventId);
        assertEventOwnerOrAdmin(event);
        if (event.getStatus() == EventStatus.CANCELLED || event.getStatus() == EventStatus.COMPLETED) {
            throw new BusinessConflictException("Cannot add categories to a " + event.getStatus() + " event");
        }
        if (ticketCategoryPerEventRepository.existsByEventIdAndTicketCategoryId(eventId, request.categoryId())) {
            throw new BusinessConflictException("Category " + request.categoryId() + " is already configured for event " + eventId);
        }

        TicketCategory category = ticketCategoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("TicketCategory not found with id: " + request.categoryId()));

        TicketCategoryPerEvent categoryPerEvent = TicketCategoryPerEvent.builder()
                .event(event)
                .ticketCategory(category)
                .unitPrice(request.unitPrice().setScale(2, RoundingMode.HALF_UP))
                .totalQuantity(request.totalQuantity())
                .reservedPlaces(0)
                .soldPlaces(0)
                .maxQuotaPerClient(request.maxQuotaPerClient())
                .build();

        event.addTicketCategory(categoryPerEvent);
        TicketCategoryPerEvent saved = ticketCategoryPerEventRepository.save(categoryPerEvent);
        return eventMapper.toCategoryResponse(saved);
    }

    @Transactional
    public EventResponse publish(Long eventId) {
        Event event = findEventOrThrow(eventId);
        assertEventOwnerOrAdmin(event);
        event.publish();
        return eventMapper.toResponse(eventRepository.save(event));
    }

    @Transactional
    public EventResponse cancel(Long eventId) {
        Event event = findEventOrThrow(eventId);
        assertEventOwnerOrAdmin(event);
        event.cancel();
        eventRepository.save(event);

        Instant now = Instant.now();

        // Automatically refund 100% of all CONFIRMED reservations and cancel their tickets
        List<Reservation> confirmedReservations = reservationRepository.findDistinctByEventIdAndStatus(
                eventId, ReservationStatus.CONFIRMED);

        for (Reservation reservation : confirmedReservations) {
            reservation.refund();
            reservationRepository.save(reservation);

            for (ReservationLine line : reservation.getLines()) {
                TicketCategoryPerEvent cat = ticketCategoryPerEventRepository.findByIdForUpdate(
                                line.getTicketCategoryPerEvent().getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Category per event not found"));
                cat.releaseSold(line.getQuantity());
                ticketCategoryPerEventRepository.save(cat);
            }

            List<Ticket> tickets = ticketRepository.findByReservationLineReservationId(reservation.getId());
            for (Ticket ticket : tickets) {
                if (ticket.getStatus() != com.eventpro.api.entity.enums.TicketStatus.USED) {
                    ticket.cancel();
                }
            }
            ticketRepository.saveAll(tickets);

            paymentRepository.findByReservationIdAndStatus(reservation.getId(), PaymentStatus.SUCCESS)
                    .ifPresent(payment -> {
                        Refund refund = Refund.builder()
                                .payment(payment)
                                .amount(payment.getAmount())
                                .reason("Automatic 100% refund due to event cancellation")
                                .requestDate(now)
                                .status(RefundStatus.APPROVED)
                                .build();
                        refundRepository.save(refund);
                    });
        }

        // Also cancel any pending reservations and release reserved stock
        List<Reservation> pendingReservations = reservationRepository.findDistinctByEventIdAndStatus(
                eventId, ReservationStatus.PENDING_PAYMENT);
        for (Reservation pending : pendingReservations) {
            pending.cancel();
            reservationRepository.save(pending);
            for (ReservationLine line : pending.getLines()) {
                TicketCategoryPerEvent cat = ticketCategoryPerEventRepository.findByIdForUpdate(
                                line.getTicketCategoryPerEvent().getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Category per event not found"));
                cat.releaseReserved(line.getQuantity());
                ticketCategoryPerEventRepository.save(cat);
            }
            if (pending.getPromotion() != null) {
                pending.getPromotion().decrementUsage();
            }
        }

        return eventMapper.toResponse(event);
    }

    @Transactional(readOnly = true)
    public EventResponse getById(Long eventId) {
        Event event = findEventOrThrow(eventId);
        if (event.getStatus() != EventStatus.PUBLISHED) {
            var user = authenticatedUserProvider.requireCurrentUser();
            if (user.getRole() != Role.ADMIN && !event.getOrganizer().getId().equals(user.getId())) {
                throw new AccessDeniedException("Cannot access an unpublished event belonging to another organizer");
            }
        }
        return eventMapper.toResponse(event);
    }

    @Transactional(readOnly = true)
    public List<EventResponse> list(EventStatus status) {
        boolean isAdmin = authenticatedUserProvider.isAdmin();
        boolean isOrganizer = authenticatedUserProvider.getCurrentUser()
                .map(u -> u.getRole() == Role.ORGANISATEUR)
                .orElse(false);

        if (!isAdmin && !isOrganizer) {
            return eventRepository.findByStatus(EventStatus.PUBLISHED).stream()
                    .map(eventMapper::toResponse)
                    .toList();
        }
        List<Event> events = (status != null) ? eventRepository.findByStatus(status) : eventRepository.findAll();
        return events.stream().map(eventMapper::toResponse).toList();
    }

    private void assertEventOwnerOrAdmin(Event event) {
        authenticatedUserProvider.getCurrentUser().ifPresent(user -> {
            if (user.getRole() != Role.ADMIN && !event.getOrganizer().getId().equals(user.getId())) {
                throw new AccessDeniedException("Cannot manage an event belonging to another organizer");
            }
        });
    }

    private Event findEventOrThrow(Long eventId) {
        return eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id: " + eventId));
    }
}
