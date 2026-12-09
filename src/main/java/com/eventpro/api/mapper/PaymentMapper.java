package com.eventpro.api.mapper;

import com.eventpro.api.dto.PaymentResponse;
import com.eventpro.api.dto.TicketResponse;
import com.eventpro.api.entity.Payment;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface PaymentMapper {

    @Mapping(target = "reservationId", source = "payment.reservation.id")
    @Mapping(target = "tickets", source = "tickets")
    PaymentResponse toResponse(Payment payment, List<TicketResponse> tickets);
}
