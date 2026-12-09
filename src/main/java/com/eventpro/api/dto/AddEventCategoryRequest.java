package com.eventpro.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record AddEventCategoryRequest(
        @NotNull Long categoryId,
        @NotNull @DecimalMin("0.00") BigDecimal unitPrice,
        @Min(1) int totalQuantity,
        @Min(1) int maxQuotaPerClient
) {
}
