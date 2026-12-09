package com.eventpro.api.entity;

import com.eventpro.api.entity.enums.TicketStatus;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.TicketAlreadyUsedException;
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

import java.time.Instant;

@Entity
@Table(name = "tickets")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(name = "issue_date", nullable = false)
    private Instant issueDate;

    @Column(name = "control_date")
    private Instant controlDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private TicketStatus status = TicketStatus.VALID;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_line_id", nullable = false)
    private ReservationLine reservationLine;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_category_per_event_id", nullable = false)
    private TicketCategoryPerEvent ticketCategoryPerEvent;

    public void use(Instant now) {
        if (this.status == TicketStatus.USED) {
            throw new TicketAlreadyUsedException("Ticket '" + code + "' has already been used");
        }
        if (this.status == TicketStatus.CANCELLED) {
            throw new BusinessConflictException("Ticket '" + code + "' is cancelled and cannot be used");
        }
        this.status = TicketStatus.USED;
        this.controlDate = now;
    }

    public void cancel() {
        if (this.status == TicketStatus.USED) {
            throw new BusinessConflictException("Used ticket '" + code + "' cannot be cancelled");
        }
        this.status = TicketStatus.CANCELLED;
    }
}
