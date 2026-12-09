package com.eventpro.api.mapper;

import com.eventpro.api.dto.EventCategoryResponse;
import com.eventpro.api.dto.EventResponse;
import com.eventpro.api.dto.TicketCategoryResponse;
import com.eventpro.api.entity.Event;
import com.eventpro.api.entity.TicketCategory;
import com.eventpro.api.entity.TicketCategoryPerEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface EventMapper {

    @Mapping(target = "organizerId", source = "organizer.id")
    @Mapping(target = "organizerName", source = "organizer.name")
    @Mapping(target = "organizationName", source = "organizer.organizationName")
    @Mapping(target = "categories", source = "ticketCategories")
    EventResponse toResponse(Event event);

    @Mapping(target = "categoryId", source = "ticketCategory.id")
    @Mapping(target = "categoryName", source = "ticketCategory.name")
    @Mapping(target = "availablePlaces", expression = "java(entity.getAvailablePlaces())")
    EventCategoryResponse toCategoryResponse(TicketCategoryPerEvent entity);

    TicketCategoryResponse toTicketCategoryResponse(TicketCategory category);
}
