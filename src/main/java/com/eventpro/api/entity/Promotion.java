package com.eventpro.api.entity;

import com.eventpro.api.entity.enums.DiscountType;
import com.eventpro.api.exception.BusinessConflictException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

@Entity
@Table(name = "promotions")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class Promotion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, length = 20)
    private DiscountType discountType;

    @Column(name = "discount_value", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountValue;

    @Column(name = "start_date", nullable = false)
    private Instant startDate;

    @Column(name = "end_date", nullable = false)
    private Instant endDate;

    @Column(name = "usage_limit", nullable = false)
    private int usageLimit;

    @Column(name = "used_count", nullable = false)
    @Builder.Default
    private int usedCount = 0;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organizer_id")
    private Organizer organizer;

    public void validateEligibility(Instant now, Long eventOrganizerId) {
        if (now.isBefore(startDate) || now.isAfter(endDate)) {
            throw new BusinessConflictException("Promotion code '" + code + "' is not active at this time");
        }
        if (organizer != null && !organizer.getId().equals(eventOrganizerId)) {
            throw new BusinessConflictException("Promotion code '" + code + "' is not valid for this event's organizer");
        }
        if (usedCount >= usageLimit) {
            throw new BusinessConflictException("Promotion code '" + code + "' has reached its usage limit");
        }
    }

    public BigDecimal calculateDiscount(BigDecimal subtotal) {
        BigDecimal normalizedSubtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal rawDiscount;
        if (discountType == DiscountType.PERCENTAGE) {
            rawDiscount = normalizedSubtotal
                    .multiply(discountValue)
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        } else {
            rawDiscount = discountValue.setScale(2, RoundingMode.HALF_UP);
        }
        return rawDiscount.min(normalizedSubtotal).max(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
    }

    public void incrementUsage() {
        if (usedCount >= usageLimit) {
            throw new BusinessConflictException("Promotion code '" + code + "' has reached its usage limit");
        }
        this.usedCount++;
    }

    public void decrementUsage() {
        if (this.usedCount > 0) {
            this.usedCount--;
        }
    }
}
