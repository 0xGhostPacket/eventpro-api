package com.eventpro.api.entity;

import com.eventpro.api.entity.enums.DiscountType;
import com.eventpro.api.entity.enums.EventStatus;
import com.eventpro.api.entity.enums.ReservationStatus;
import com.eventpro.api.entity.enums.TicketStatus;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.InsufficientStockException;
import com.eventpro.api.exception.InvalidRequestException;
import com.eventpro.api.exception.TicketAlreadyUsedException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DomainRulesTest {

    @Test
    void eventPublish_succeedsWithCategoryAndValidDates() {
        Instant now = Instant.now();
        Event event = Event.builder()
                .title("Tech Conf")
                .location("Casablanca")
                .salesOpeningDate(now.plus(1, ChronoUnit.DAYS))
                .salesClosingDate(now.plus(5, ChronoUnit.DAYS))
                .startDate(now.plus(5, ChronoUnit.DAYS))
                .endDate(now.plus(6, ChronoUnit.DAYS))
                .organizer(Organizer.builder().id(1L).name("Org").email("o@x.ma").organizationName("OrgCo").build())
                .build();

        TicketCategoryPerEvent cat = TicketCategoryPerEvent.builder()
                .ticketCategory(TicketCategory.builder().id(1L).name("VIP").build())
                .unitPrice(new BigDecimal("500.00"))
                .totalQuantity(100)
                .maxQuotaPerClient(5)
                .build();
        event.addTicketCategory(cat);

        event.publish();

        assertThat(event.getStatus()).isEqualTo(EventStatus.PUBLISHED);
    }

    @Test
    void eventPublish_failsWithoutCategoriesOrInvalidDates() {
        Instant now = Instant.now();
        Event event = Event.builder()
                .title("Tech Conf")
                .location("Casablanca")
                .salesOpeningDate(now.plus(1, ChronoUnit.DAYS))
                .salesClosingDate(now.plus(5, ChronoUnit.DAYS))
                .startDate(now.plus(6, ChronoUnit.DAYS))
                .endDate(now.plus(7, ChronoUnit.DAYS))
                .organizer(Organizer.builder().id(1L).name("Org").email("o@x.ma").organizationName("OrgCo").build())
                .build();

        assertThatThrownBy(event::publish)
                .isInstanceOf(BusinessConflictException.class)
                .hasMessageContaining("at least one ticket category");

        event.addTicketCategory(TicketCategoryPerEvent.builder()
                .ticketCategory(TicketCategory.builder().id(1L).name("VIP").build())
                .unitPrice(new BigDecimal("500.00"))
                .totalQuantity(10)
                .maxQuotaPerClient(2)
                .build());
        event.setSalesClosingDate(now.plus(10, ChronoUnit.DAYS));

        assertThatThrownBy(event::publish)
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void stockTransitions_reserveConfirmAndRelease() {
        TicketCategoryPerEvent stock = TicketCategoryPerEvent.builder()
                .ticketCategory(TicketCategory.builder().id(1L).name("Standard").build())
                .unitPrice(new BigDecimal("200.00"))
                .totalQuantity(10)
                .maxQuotaPerClient(4)
                .build();

        assertThat(stock.getAvailablePlaces()).isEqualTo(10);

        stock.reserve(3);
        assertThat(stock.getReservedPlaces()).isEqualTo(3);
        assertThat(stock.getAvailablePlaces()).isEqualTo(7);

        stock.confirmSale(3);
        assertThat(stock.getReservedPlaces()).isZero();
        assertThat(stock.getSoldPlaces()).isEqualTo(3);
        assertThat(stock.getAvailablePlaces()).isEqualTo(7);

        assertThatThrownBy(() -> stock.reserve(8))
                .isInstanceOf(InsufficientStockException.class);

        stock.releaseSold(2);
        assertThat(stock.getSoldPlaces()).isEqualTo(1);
        assertThat(stock.getAvailablePlaces()).isEqualTo(9);
    }

    @Test
    void promotion_percentageAndFixedDiscountCalculations() {
        Instant now = Instant.now();
        Promotion pctPromo = Promotion.builder()
                .code("SAVE20")
                .discountType(DiscountType.PERCENTAGE)
                .discountValue(new BigDecimal("20.00"))
                .startDate(now.minus(1, ChronoUnit.HOURS))
                .endDate(now.plus(1, ChronoUnit.HOURS))
                .usageLimit(2)
                .build();

        pctPromo.validateEligibility(now, 99L);
        assertThat(pctPromo.calculateDiscount(new BigDecimal("333.33")))
                .isEqualByComparingTo(new BigDecimal("66.67"));

        Promotion fixedPromo = Promotion.builder()
                .code("FLAT500")
                .discountType(DiscountType.FIXED_AMOUNT)
                .discountValue(new BigDecimal("500.00"))
                .startDate(now.minus(1, ChronoUnit.HOURS))
                .endDate(now.plus(1, ChronoUnit.HOURS))
                .usageLimit(1)
                .organizer(Organizer.builder().id(10L).name("Org").email("o@x.ma").organizationName("Org").build())
                .build();

        assertThat(fixedPromo.calculateDiscount(new BigDecimal("300.00")))
                .isEqualByComparingTo(new BigDecimal("300.00"));
        assertThatThrownBy(() -> fixedPromo.validateEligibility(now, 11L))
                .isInstanceOf(BusinessConflictException.class);
    }

    @Test
    void ticket_useAndCancelTransitions() {
        Instant now = Instant.now();
        Ticket validTicket = Ticket.builder()
                .code("QR-123")
                .issueDate(now)
                .status(TicketStatus.VALID)
                .build();

        validTicket.use(now);
        assertThat(validTicket.getStatus()).isEqualTo(TicketStatus.USED);
        assertThat(validTicket.getControlDate()).isEqualTo(now);

        assertThatThrownBy(() -> validTicket.use(now))
                .isInstanceOf(TicketAlreadyUsedException.class);
        assertThatThrownBy(validTicket::cancel)
                .isInstanceOf(BusinessConflictException.class);

        Ticket cancelledTicket = Ticket.builder()
                .code("QR-456")
                .issueDate(now)
                .status(TicketStatus.VALID)
                .build();
        cancelledTicket.cancel();
        assertThat(cancelledTicket.getStatus()).isEqualTo(TicketStatus.CANCELLED);
        assertThatThrownBy(() -> cancelledTicket.use(now))
                .isInstanceOf(BusinessConflictException.class);
    }

    @Test
    void reservation_statusTransitions() {
        Instant now = Instant.now();
        Reservation res = Reservation.builder()
                .reference("RES-1")
                .creationDate(now.minus(11, ChronoUnit.MINUTES))
                .expirationDate(now.minus(1, ChronoUnit.MINUTES))
                .subtotalAmount(new BigDecimal("100.00"))
                .discountAmount(BigDecimal.ZERO)
                .totalAmount(new BigDecimal("100.00"))
                .build();

        assertThat(res.isExpiredAt(now)).isTrue();
        res.confirm();
        assertThat(res.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);
        res.refund();
        assertThat(res.getStatus()).isEqualTo(ReservationStatus.REFUNDED);
    }
}
