package com.eventpro.api.controller;

import com.eventpro.api.dto.CheckInRequest;
import com.eventpro.api.dto.CheckInResponse;
import com.eventpro.api.dto.TicketResponse;
import com.eventpro.api.exception.InvalidRequestException;
import com.eventpro.api.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Tickets", description = "Digital ticket lookup and event entrance check-in validation")
public class TicketController {

    private final TicketService ticketService;

    @PostMapping({"/check-in", "/tickets/check-in"})
    @PreAuthorize("hasAnyRole('AGENT', 'ADMIN')")
    @Operation(summary = "Validate and check in a ticket at the event entrance")
    public CheckInResponse checkIn(@Valid @RequestBody CheckInRequest request) {
        return ticketService.checkIn(request);
    }

    @GetMapping("/tickets/{code}")
    @PreAuthorize("hasAnyRole('CLIENT', 'ORGANISATEUR', 'AGENT', 'ADMIN')")
    @Operation(summary = "Get ticket details by unique ticket code")
    public TicketResponse getByCode(@PathVariable String code) {
        return ticketService.getByCode(code);
    }

    @GetMapping("/tickets")
    @PreAuthorize("hasAnyRole('CLIENT', 'ORGANISATEUR', 'AGENT', 'ADMIN')")
    @Operation(summary = "List tickets by clientId or reservationId")
    public List<TicketResponse> list(
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) Long reservationId) {
        if (reservationId != null) {
            return ticketService.listByReservation(reservationId);
        }
        if (clientId != null) {
            return ticketService.listByClient(clientId);
        }
        throw new InvalidRequestException("Either clientId or reservationId query parameter is required");
    }
}
