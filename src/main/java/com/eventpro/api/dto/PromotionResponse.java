package com.eventpro.api.dto;

import com.eventpro.api.entity.enums.DiscountType;

import java.math.BigDecimal;
import java.time.Instant;

public record PromotionResponse(
        Long id,
        String code,
        DiscountType discountType,
        BigDecimal discountValue,
        Instant startDate,
        Instant endDate,
        int usageLimit,
        int usedCount,
        Long organizerId
) {
}
