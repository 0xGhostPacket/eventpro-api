package com.eventpro.api.controller;

import com.eventpro.api.dto.CreateReservationRequest;
import com.eventpro.api.dto.ReservationResponse;
import com.eventpro.api.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CLIENT', 'ADMIN')")
@Tag(name = "Reservations", description = "Ticket reservation creation, lookup, and cancellation")
public class ReservationController {

    private final ReservationService reservationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a temporary ticket reservation (10-minute hold)")
    public ReservationResponse create(@Valid @RequestBody CreateReservationRequest request) {
        return reservationService.create(request);
    }

    @GetMapping("/{reservationId}")
    @Operation(summary = "Get a reservation by ID")
    public ReservationResponse getById(@PathVariable Long reservationId) {
        return reservationService.getById(reservationId);
    }

    @GetMapping
    @Operation(summary = "List reservations for a client")
    public List<ReservationResponse> listByClient(@RequestParam Long clientId) {
        return reservationService.listByClient(clientId);
    }

    @PostMapping("/{reservationId}/cancel")
    @Operation(summary = "Cancel a pending reservation and release reserved tickets")
    public ReservationResponse cancel(
            @PathVariable Long reservationId,
            @RequestParam Long clientId) {
        return reservationService.cancel(reservationId, clientId);
    }
}
