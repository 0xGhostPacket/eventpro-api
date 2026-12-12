package com.eventpro.api.service;

import com.eventpro.api.dto.CreateReservationRequest;
import com.eventpro.api.dto.ReservationLineRequest;
import com.eventpro.api.dto.ReservationResponse;
import com.eventpro.api.entity.Client;
import com.eventpro.api.entity.Event;
import com.eventpro.api.entity.Organizer;
import com.eventpro.api.entity.Promotion;
import com.eventpro.api.entity.Reservation;
import com.eventpro.api.entity.TicketCategory;
import com.eventpro.api.entity.TicketCategoryPerEvent;
import com.eventpro.api.entity.enums.DiscountType;
import com.eventpro.api.entity.enums.EventStatus;
import com.eventpro.api.entity.enums.ReservationStatus;
import com.eventpro.api.exception.BusinessConflictException;
import com.eventpro.api.exception.InsufficientStockException;
import com.eventpro.api.mapper.ReservationMapper;
import com.eventpro.api.repository.ClientRepository;
import com.eventpro.api.repository.PromotionRepository;
import com.eventpro.api.repository.ReservationRepository;
import com.eventpro.api.repository.TicketCategoryPerEventRepository;
import com.eventpro.api.security.AuthenticatedUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private TicketCategoryPerEventRepository ticketCategoryPerEventRepository;

    @Mock
    private PromotionRepository promotionRepository;

    @Mock
    private ReservationMapper reservationMapper;

    @Mock
    private AuthenticatedUserProvider authenticatedUserProvider;

    @InjectMocks
    private ReservationService reservationService;

    private Client client;
    private Event publishedEvent;
    private TicketCategoryPerEvent vipCategory;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(reservationService, "expirationMinutes", 10L);

        Instant now = Instant.now();
        Organizer organizer = Organizer.builder().id(10L).name("Org").email("org@eventpro.ma").organizationName("OrgCo").build();
        client = Client.builder().id(1L).name("Sara").email("sara@eventpro.ma").phone("+212600000000").build();

        publishedEvent = Event.builder()
                .id(100L)
                .title("Tech Conf")
                .location("Casablanca")
                .salesOpeningDate(now.minus(1, ChronoUnit.DAYS))
                .salesClosingDate(now.plus(5, ChronoUnit.DAYS))
                .startDate(now.plus(6, ChronoUnit.DAYS))
                .endDate(now.plus(7, ChronoUnit.DAYS))
                .status(EventStatus.PUBLISHED)
                .organizer(organizer)
                .build();

        vipCategory = TicketCategoryPerEvent.builder()
                .id(200L)
                .event(publishedEvent)
                .ticketCategory(TicketCategory.builder().id(1L).name("VIP").build())
                .unitPrice(new BigDecimal("250.00"))
                .totalQuantity(10)
                .reservedPlaces(0)
                .soldPlaces(0)
                .maxQuotaPerClient(4)
                .build();
    }

    @Test
    void create_withPercentagePromo_calculatesDiscountAndReservesStock() {
        Instant now = Instant.now();
        Promotion promo = Promotion.builder()
                .id(50L)
                .code("SAVE20")
                .discountType(DiscountType.PERCENTAGE)
                .discountValue(new BigDecimal("20.00"))
                .startDate(now.minus(1, ChronoUnit.DAYS))
                .endDate(now.plus(2, ChronoUnit.DAYS))
                .usageLimit(100)
                .usedCount(0)
                .build();

        when(clientRepository.findById(1L)).thenReturn(Optional.of(client));
        when(ticketCategoryPerEventRepository.findAllByIdInOrderByIdAscForUpdate(List.of(200L)))
                .thenReturn(List.of(vipCategory));
        when(reservationRepository.sumQuantityByClientAndCategoryAndStatuses(eq(1L), eq(200L), anyList()))
                .thenReturn(0);
        when(promotionRepository.findByCodeForUpdate("SAVE20")).thenReturn(Optional.of(promo));
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(reservationMapper.toResponse(any(Reservation.class))).thenAnswer(inv -> {
            Reservation r = inv.getArgument(0);
            return new ReservationResponse(1L, r.getReference(), r.getCreationDate(), r.getExpirationDate(),
                    r.getStatus(), r.getSubtotalAmount(), r.getDiscountAmount(), r.getTotalAmount(),
                    1L, "SAVE20", List.of());
        });

        ReservationResponse response = reservationService.create(new CreateReservationRequest(
                1L, List.of(new ReservationLineRequest(200L, 2)), "SAVE20"
        ));

        assertThat(response.subtotalAmount()).isEqualByComparingTo("500.00");
        assertThat(response.discountAmount()).isEqualByComparingTo("100.00");
        assertThat(response.totalAmount()).isEqualByComparingTo("400.00");
        assertThat(response.status()).isEqualTo(ReservationStatus.PENDING_PAYMENT);
        assertThat(vipCategory.getReservedPlaces()).isEqualTo(2);
        assertThat(promo.getUsedCount()).isEqualTo(1);

        ArgumentCaptor<Reservation> captor = ArgumentCaptor.forClass(Reservation.class);
        verify(reservationRepository).save(captor.capture());
        assertThat(captor.getValue().getExpirationDate())
                .isAfter(captor.getValue().getCreationDate().plus(9, ChronoUnit.MINUTES));
    }

    @Test
    void create_withFixedAmountPromoExceedingSubtotal_floorsTotalAtZero() {
        Instant now = Instant.now();
        Promotion promo = Promotion.builder()
                .id(51L)
                .code("FLAT999")
                .discountType(DiscountType.FIXED_AMOUNT)
                .discountValue(new BigDecimal("999.00"))
                .startDate(now.minus(1, ChronoUnit.DAYS))
                .endDate(now.plus(2, ChronoUnit.DAYS))
                .usageLimit(10)
                .usedCount(0)
                .build();

        when(clientRepository.findById(1L)).thenReturn(Optional.of(client));
        when(ticketCategoryPerEventRepository.findAllByIdInOrderByIdAscForUpdate(List.of(200L)))
                .thenReturn(List.of(vipCategory));
        when(reservationRepository.sumQuantityByClientAndCategoryAndStatuses(eq(1L), eq(200L), anyList()))
                .thenReturn(0);
        when(promotionRepository.findByCodeForUpdate("FLAT999")).thenReturn(Optional.of(promo));
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(reservationMapper.toResponse(any(Reservation.class))).thenAnswer(inv -> {
            Reservation r = inv.getArgument(0);
            return new ReservationResponse(1L, r.getReference(), r.getCreationDate(), r.getExpirationDate(),
                    r.getStatus(), r.getSubtotalAmount(), r.getDiscountAmount(), r.getTotalAmount(),
                    1L, "FLAT999", List.of());
        });

        ReservationResponse response = reservationService.create(new CreateReservationRequest(
                1L, List.of(new ReservationLineRequest(200L, 1)), "FLAT999"
        ));

        assertThat(response.subtotalAmount()).isEqualByComparingTo("250.00");
        assertThat(response.discountAmount()).isEqualByComparingTo("250.00");
        assertThat(response.totalAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    void create_whenQuotaExceeded_throwsBusinessConflict() {
        when(clientRepository.findById(1L)).thenReturn(Optional.of(client));
        when(ticketCategoryPerEventRepository.findAllByIdInOrderByIdAscForUpdate(List.of(200L)))
                .thenReturn(List.of(vipCategory));
        when(reservationRepository.sumQuantityByClientAndCategoryAndStatuses(eq(1L), eq(200L), anyList()))
                .thenReturn(3);

        assertThatThrownBy(() -> reservationService.create(new CreateReservationRequest(
                1L, List.of(new ReservationLineRequest(200L, 2)), null
        )))
                .isInstanceOf(BusinessConflictException.class)
                .hasMessageContaining("quota exceeded");
    }

    @Test
    void create_whenStockInsufficient_throwsInsufficientStock() {
        vipCategory.setSoldPlaces(9);
        when(clientRepository.findById(1L)).thenReturn(Optional.of(client));
        when(ticketCategoryPerEventRepository.findAllByIdInOrderByIdAscForUpdate(List.of(200L)))
                .thenReturn(List.of(vipCategory));
        when(reservationRepository.sumQuantityByClientAndCategoryAndStatuses(eq(1L), eq(200L), anyList()))
                .thenReturn(0);

        assertThatThrownBy(() -> reservationService.create(new CreateReservationRequest(
                1L, List.of(new ReservationLineRequest(200L, 2)), null
        )))
                .isInstanceOf(InsufficientStockException.class);
    }
}
