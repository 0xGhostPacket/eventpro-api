package com.eventpro.api.controller;

import com.eventpro.api.dto.AddEventCategoryRequest;
import com.eventpro.api.dto.CreateEventRequest;
import com.eventpro.api.dto.EventCategoryResponse;
import com.eventpro.api.dto.EventResponse;
import com.eventpro.api.dto.UpdateEventRequest;
import com.eventpro.api.entity.enums.EventStatus;
import com.eventpro.api.service.EventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
@Tag(name = "Events", description = "Event creation, configuration, publishing, cancellation, and discovery")
public class EventController {

    private final EventService eventService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ORGANISATEUR', 'ADMIN')")
    @Operation(summary = "Create a new event in DRAFT status")
    public EventResponse create(@Valid @RequestBody CreateEventRequest request) {
        return eventService.create(request);
    }

    @PutMapping("/{eventId}")
    @PreAuthorize("hasAnyRole('ORGANISATEUR', 'ADMIN')")
    @Operation(summary = "Update a DRAFT event")
    public EventResponse update(@PathVariable Long eventId, @Valid @RequestBody UpdateEventRequest request) {
        return eventService.update(eventId, request);
    }

    @PostMapping("/{eventId}/categories")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ORGANISATEUR', 'ADMIN')")
    @Operation(summary = "Attach a ticket category and capacity to an event")
    public EventCategoryResponse addCategory(
            @PathVariable Long eventId,
            @Valid @RequestBody AddEventCategoryRequest request) {
        return eventService.addCategory(eventId, request);
    }

    @PostMapping("/{eventId}/publish")
    @PreAuthorize("hasAnyRole('ORGANISATEUR', 'ADMIN')")
    @Operation(summary = "Publish an event")
    public EventResponse publish(@PathVariable Long eventId) {
        return eventService.publish(eventId);
    }

    @PostMapping("/{eventId}/cancel")
    @PreAuthorize("hasAnyRole('ORGANISATEUR', 'ADMIN')")
    @Operation(summary = "Cancel an event and automatically refund confirmed reservations")
    public EventResponse cancel(@PathVariable Long eventId) {
        return eventService.cancel(eventId);
    }

    @GetMapping("/{eventId}")
    @Operation(summary = "Get event details by ID")
    public EventResponse getById(@PathVariable Long eventId) {
        return eventService.getById(eventId);
    }

    @GetMapping
    @Operation(summary = "List events, optionally filtered by status")
    public List<EventResponse> list(@RequestParam(required = false) EventStatus status) {
        return eventService.list(status);
    }
}
