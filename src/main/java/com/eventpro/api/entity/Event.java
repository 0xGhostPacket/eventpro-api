package com.eventpro.api.entity;

import com.eventpro.api.entity.enums.EventStatus;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.InvalidRequestException;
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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "events", indexes = {
        @Index(name = "idx_events_status", columnList = "status"),
        @Index(name = "idx_events_organizer", columnList = "organizer_id")
})
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false)
    private String location;

    @Column(name = "start_date", nullable = false)
    private Instant startDate;

    @Column(name = "end_date", nullable = false)
    private Instant endDate;

    @Column(name = "sales_opening_date", nullable = false)
    private Instant salesOpeningDate;

    @Column(name = "sales_closing_date", nullable = false)
    private Instant salesClosingDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private EventStatus status = EventStatus.DRAFT;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organizer_id", nullable = false)
    private Organizer organizer;

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<TicketCategoryPerEvent> ticketCategories = new ArrayList<>();

    public void validateChronologicalDates() {
        if (salesOpeningDate == null || salesClosingDate == null || startDate == null || endDate == null) {
            throw new InvalidRequestException("All event dates are required");
        }
        if (!salesOpeningDate.isBefore(salesClosingDate)) {
            throw new InvalidRequestException("salesOpeningDate must be strictly before salesClosingDate");
        }
        if (salesClosingDate.isAfter(startDate)) {
            throw new InvalidRequestException("salesClosingDate must be before or equal to startDate");
        }
        if (!startDate.isBefore(endDate)) {
            throw new InvalidRequestException("startDate must be strictly before endDate");
        }
    }

    public void publish() {
        if (this.status != EventStatus.DRAFT) {
            throw new BusinessConflictException("Only DRAFT events can be published");
        }
        if (this.ticketCategories == null || this.ticketCategories.isEmpty()) {
            throw new BusinessConflictException("Event must have at least one ticket category before publishing");
        }
        validateChronologicalDates();
        this.status = EventStatus.PUBLISHED;
    }

    public void cancel() {
        if (this.status == EventStatus.CANCELLED) {
            throw new BusinessConflictException("Event is already cancelled");
        }
        if (this.status == EventStatus.COMPLETED) {
            throw new BusinessConflictException("Completed event cannot be cancelled");
        }
        this.status = EventStatus.CANCELLED;
    }

    public void complete() {
        if (this.status != EventStatus.PUBLISHED) {
            throw new BusinessConflictException("Only PUBLISHED events can be completed");
        }
        this.status = EventStatus.COMPLETED;
    }

    public boolean isSalesOpenAt(Instant now) {
        return this.status == EventStatus.PUBLISHED
                && !now.isBefore(this.salesOpeningDate)
                && !now.isAfter(this.salesClosingDate);
    }

    public void addTicketCategory(TicketCategoryPerEvent categoryPerEvent) {
        categoryPerEvent.setEvent(this);
        this.ticketCategories.add(categoryPerEvent);
    }
}
