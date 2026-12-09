package com.eventpro.api.entity;

import com.eventpro.api.entity.enums.ReservationStatus;
import com.eventpro.api.exception.BusinessConflictException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "reservations", indexes = {
        @Index(name = "idx_reservations_status_exp", columnList = "status, expiration_date"),
        @Index(name = "idx_reservations_client", columnList = "client_id")
})
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String reference;

    @Column(name = "creation_date", nullable = false)
    private Instant creationDate;

    @Column(name = "expiration_date", nullable = false)
    private Instant expirationDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    @Builder.Default
    private ReservationStatus status = ReservationStatus.PENDING_PAYMENT;

    @Column(name = "subtotal_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotalAmount;

    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountAmount;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "promotion_id")
    private Promotion promotion;

    @OneToMany(mappedBy = "reservation", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ReservationLine> lines = new ArrayList<>();

    public void addLine(ReservationLine line) {
        line.setReservation(this);
        this.lines.add(line);
    }

    public boolean isExpiredAt(Instant now) {
        return this.expirationDate.isBefore(now);
    }

    public void confirm() {
        if (this.status != ReservationStatus.PENDING_PAYMENT) {
            throw new BusinessConflictException("Only PENDING_PAYMENT reservations can be confirmed (current: " + status + ")");
        }
        this.status = ReservationStatus.CONFIRMED;
    }

    public void expire() {
        if (this.status != ReservationStatus.PENDING_PAYMENT) {
            throw new BusinessConflictException("Only PENDING_PAYMENT reservations can expire (current: " + status + ")");
        }
        this.status = ReservationStatus.EXPIRED;
    }

    public void cancel() {
        if (this.status != ReservationStatus.PENDING_PAYMENT && this.status != ReservationStatus.CONFIRMED) {
            throw new BusinessConflictException("Reservation cannot be cancelled in status: " + status);
        }
        this.status = ReservationStatus.CANCELLED;
    }

    public void refund() {
        if (this.status != ReservationStatus.CONFIRMED) {
            throw new BusinessConflictException("Only CONFIRMED reservations can be refunded (current: " + status + ")");
        }
        this.status = ReservationStatus.REFUNDED;
    }
}
