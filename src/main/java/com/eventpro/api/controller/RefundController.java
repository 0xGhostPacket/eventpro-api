package com.eventpro.api.controller;

import com.eventpro.api.dto.CreateRefundRequest;
import com.eventpro.api.dto.RefundResponse;
import com.eventpro.api.service.RefundService;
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
@RequestMapping("/api/refunds")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CLIENT', 'ADMIN')")
@Tag(name = "Refunds", description = "Customer refund requests and refund history")
public class RefundController {

    private final RefundService refundService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Request a full refund for a confirmed reservation (at least 48 hours before event)")
    public RefundResponse requestRefund(@Valid @RequestBody CreateRefundRequest request) {
        return refundService.requestRefund(request);
    }

    @GetMapping("/{refundId}")
    @Operation(summary = "Get a refund by ID")
    public RefundResponse getById(@PathVariable Long refundId) {
        return refundService.getById(refundId);
    }

    @GetMapping
    @Operation(summary = "List refunds for a client")
    public List<RefundResponse> listByClient(@RequestParam Long clientId) {
        return refundService.listByClient(clientId);
    }
}
