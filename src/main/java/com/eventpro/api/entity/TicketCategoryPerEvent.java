package com.eventpro.api.entity;

import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.InsufficientStockException;
import com.eventpro.api.exception.InvalidRequestException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Entity
@Table(
        name = "ticket_categories_per_event",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_event_category", columnNames = {"event_id", "category_id"})
        }
)
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class TicketCategoryPerEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private TicketCategory ticketCategory;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "total_quantity", nullable = false)
    private int totalQuantity;

    @Column(name = "reserved_places", nullable = false)
    @Builder.Default
    private int reservedPlaces = 0;

    @Column(name = "sold_places", nullable = false)
    @Builder.Default
    private int soldPlaces = 0;

    @Column(name = "max_quota_per_client", nullable = false)
    private int maxQuotaPerClient;

    public int getAvailablePlaces() {
        return totalQuantity - (reservedPlaces + soldPlaces);
    }

    public BigDecimal getNormalizedUnitPrice() {
        return unitPrice.setScale(2, RoundingMode.HALF_UP);
    }

    public void reserve(int quantity) {
        if (quantity <= 0) {
            throw new InvalidRequestException("Requested quantity must be positive");
        }
        int available = getAvailablePlaces();
        if (available < quantity) {
            throw new InsufficientStockException(
                    "Insufficient stock for category '" +
                    (ticketCategory != null ? ticketCategory.getName() : id) +
                    "': requested " + quantity + ", available " + available
            );
        }
        this.reservedPlaces += quantity;
    }

    public void releaseReserved(int quantity) {
        if (quantity <= 0) {
            return;
        }
        this.reservedPlaces = Math.max(0, this.reservedPlaces - quantity);
    }

    public void confirmSale(int quantity) {
        if (quantity <= 0) {
            throw new InvalidRequestException("Quantity to confirm must be positive");
        }
        if (this.reservedPlaces < quantity) {
            throw new BusinessConflictException("Reserved places (" + reservedPlaces + ") less than quantity (" + quantity + ")");
        }
        this.reservedPlaces -= quantity;
        this.soldPlaces += quantity;
    }

    public void releaseSold(int quantity) {
        if (quantity <= 0) {
            return;
        }
        this.soldPlaces = Math.max(0, this.soldPlaces - quantity);
    }
}
