package com.eventpro.api.dto;

import java.math.BigDecimal;

public record EventCategoryResponse(
        Long id,
        Long categoryId,
        String categoryName,
        BigDecimal unitPrice,
        int totalQuantity,
        int reservedPlaces,
        int soldPlaces,
        int availablePlaces,
        int maxQuotaPerClient
) {
}
