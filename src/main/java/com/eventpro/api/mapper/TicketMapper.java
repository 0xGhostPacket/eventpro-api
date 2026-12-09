package com.eventpro.api.mapper;

import com.eventpro.api.dto.TicketResponse;
import com.eventpro.api.entity.Ticket;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface TicketMapper {

    @Mapping(target = "reservationLineId", source = "reservationLine.id")
    @Mapping(target = "ticketCategoryPerEventId", source = "ticketCategoryPerEvent.id")
    @Mapping(target = "categoryName", source = "ticketCategoryPerEvent.ticketCategory.name")
    @Mapping(target = "eventId", source = "ticketCategoryPerEvent.event.id")
    @Mapping(target = "eventTitle", source = "ticketCategoryPerEvent.event.title")
    TicketResponse toResponse(Ticket ticket);
}
