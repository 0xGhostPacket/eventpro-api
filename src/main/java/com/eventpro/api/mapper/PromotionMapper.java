package com.eventpro.api.mapper;

import com.eventpro.api.dto.PromotionResponse;
import com.eventpro.api.entity.Promotion;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface PromotionMapper {

    @Mapping(target = "organizerId", source = "organizer.id")
    PromotionResponse toResponse(Promotion promotion);
}
