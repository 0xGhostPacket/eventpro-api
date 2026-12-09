package com.eventpro.api.mapper;

import com.eventpro.api.dto.ReservationLineResponse;
import com.eventpro.api.dto.ReservationResponse;
import com.eventpro.api.entity.Reservation;
import com.eventpro.api.entity.ReservationLine;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ReservationMapper {

    @Mapping(target = "clientId", source = "client.id")
    @Mapping(target = "promoCode", source = "promotion.code")
    ReservationResponse toResponse(Reservation reservation);

    @Mapping(target = "ticketCategoryPerEventId", source = "ticketCategoryPerEvent.id")
    @Mapping(target = "categoryName", source = "ticketCategoryPerEvent.ticketCategory.name")
    ReservationLineResponse toLineResponse(ReservationLine line);
}
