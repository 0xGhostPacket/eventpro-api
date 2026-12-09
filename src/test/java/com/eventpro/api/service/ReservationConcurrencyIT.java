package com.eventpro.api.service;

import com.eventpro.api.dto.CreateReservationRequest;
import com.eventpro.api.dto.ReservationLineRequest;
import com.eventpro.api.entity.Client;
import com.eventpro.api.entity.Event;
import com.eventpro.api.entity.Organizer;
import com.eventpro.api.entity.TicketCategory;
import com.eventpro.api.entity.TicketCategoryPerEvent;
import com.eventpro.api.entity.enums.EventStatus;
import com.eventpro.api.exception.InsufficientStockException;
import com.eventpro.api.repository.ClientRepository;
import com.eventpro.api.repository.EventRepository;
import com.eventpro.api.repository.OrganizerRepository;
import com.eventpro.api.repository.TicketCategoryPerEventRepository;
import com.eventpro.api.repository.TicketCategoryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class ReservationConcurrencyIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private OrganizerRepository organizerRepository;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private TicketCategoryRepository ticketCategoryRepository;

    @Autowired
    private TicketCategoryPerEventRepository ticketCategoryPerEventRepository;

    @Test
    void concurrentReservationsForLastTicket_onlyOneSucceedsAndAvailableIsZero() throws Exception {
        Instant now = Instant.now();
        Organizer organizer = organizerRepository.save(Organizer.builder()
                .name("Org").email("org-conc@eventpro.ma").organizationName("ConcOrg").build());

        Event event = eventRepository.save(Event.builder()
                .title("Sold Out Show")
                .location("Rabat")
                .salesOpeningDate(now.minus(1, ChronoUnit.DAYS))
                .salesClosingDate(now.plus(5, ChronoUnit.DAYS))
                .startDate(now.plus(6, ChronoUnit.DAYS))
                .endDate(now.plus(7, ChronoUnit.DAYS))
                .status(EventStatus.PUBLISHED)
                .organizer(organizer)
                .build());

        TicketCategory category = ticketCategoryRepository.save(TicketCategory.builder().name("LAST_SEAT").build());

        TicketCategoryPerEvent categoryPerEvent = ticketCategoryPerEventRepository.save(TicketCategoryPerEvent.builder()
                .event(event)
                .ticketCategory(category)
                .unitPrice(new BigDecimal("300.00"))
                .totalQuantity(1)
                .reservedPlaces(0)
                .soldPlaces(0)
                .maxQuotaPerClient(5)
                .build());

        int threadCount = 12;
        List<Client> clients = new ArrayList<>();
        for (int i = 0; i < threadCount; i++) {
            clients.add(clientRepository.save(Client.builder()
                    .name("Client " + i)
                    .email("client-" + i + "@eventpro.ma")
                    .phone("+2126000000" + String.format("%02d", i))
                    .build()));
        }

        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger stockFailureCount = new AtomicInteger();

        try (ExecutorService executor = Executors.newFixedThreadPool(threadCount)) {
            List<Future<?>> futures = new ArrayList<>();
            for (Client client : clients) {
                Callable<Void> task = () -> {
                    readyLatch.countDown();
                    startLatch.await();
                    try {
                        reservationService.create(new CreateReservationRequest(
                                client.getId(),
                                List.of(new ReservationLineRequest(categoryPerEvent.getId(), 1)),
                                null
                        ));
                        successCount.incrementAndGet();
                    } catch (InsufficientStockException ex) {
                        stockFailureCount.incrementAndGet();
                    }
                    return null;
                };
                futures.add(executor.submit(task));
            }

            readyLatch.await();
            startLatch.countDown();
            for (Future<?> future : futures) {
                future.get();
            }
        }

        TicketCategoryPerEvent reloaded = ticketCategoryPerEventRepository
                .findById(categoryPerEvent.getId())
                .orElseThrow();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(stockFailureCount.get()).isEqualTo(threadCount - 1);
        assertThat(reloaded.getAvailablePlaces()).isZero();
        assertThat(reloaded.getReservedPlaces()).isEqualTo(1);
    }
}
