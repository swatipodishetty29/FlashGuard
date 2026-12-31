
package com.swati.portfolio.flashguard;

import com.swati.portfolio.flashguard.domain.*;
import com.swati.portfolio.flashguard.repo.*;
import com.swati.portfolio.flashguard.service.FlashSaleService;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.time.Instant;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class FlashSaleServiceTest {

    @Autowired
    FlashSaleService service;

    @Autowired
    InventoryRepository inventory;

    @Autowired
    ReservationRepository reservations;

    @BeforeEach
    void clean() {
        reservations.deleteAll();
        inventory.deleteAll();
    }

    @Test
    void concurrentReservationsNeverOversell() throws Exception {

        service.addStock("PHONE-1", 10);

        ExecutorService pool = Executors.newFixedThreadPool(30);
        CountDownLatch start = new CountDownLatch(1);

        AtomicInteger success = new AtomicInteger();
        var tasks = new java.util.ArrayList<Future<?>>();

        for (int n = 0; n < 100; n++) {
            final int id = n;

            tasks.add(pool.submit(() -> {
                start.await();

                try {
                    service.reserve("PHONE-1", 1, "req-" + id);
                    success.incrementAndGet();
                } catch (IllegalStateException ignored) {
                }

                return null;
            }));
        }

        start.countDown();

        for (var f : tasks) {
            f.get(20, TimeUnit.SECONDS);
        }

        pool.shutdownNow();

        assertEquals(10, success.get());

        var stock = service.stock("PHONE-1");

        assertEquals(0, stock.getAvailable());
        assertEquals(10, stock.getReserved());
    }

    @Test
    void idempotencyKeyDoesNotReserveTwice() {

        service.addStock("PHONE-2", 5);

        var a = service.reserve("PHONE-2", 2, "same-key");
        var b = service.reserve("PHONE-2", 2, "same-key");

        assertEquals(a.getId(), b.getId());
        assertEquals(3, service.stock("PHONE-2").getAvailable());
    }

    @Test
    void reusingIdempotencyKeyWithDifferentRequestIsRejected() {

        service.addStock("PHONE-3", 10);

        service.reserve("PHONE-3", 2, "same-request-key");

        assertThrows(
                IllegalArgumentException.class,
                () -> service.reserve("PHONE-3", 3, "same-request-key")
        );

        assertEquals(8, service.stock("PHONE-3").getAvailable());
    }

    @Test
    void cancellingSameReservationTwiceDoesNotReleaseStockTwice() {

        service.addStock("PHONE-4", 5);

        var reservation = service.reserve("PHONE-4", 2, "cancel-test-key");

        service.cancel(reservation.getId());
        service.cancel(reservation.getId());

        var stock = service.stock("PHONE-4");

        assertEquals(5, stock.getAvailable());
        assertEquals(0, stock.getReserved());
    }

    @Test
    void expiredReservationCannotBeConfirmed() {

        service.addStock("PHONE-5", 5);

        var reservation = new Reservation(
                "PHONE-5",
                2,
                "expired-test-key",
                Instant.now().minus(Duration.ofMinutes(1))
        );

        var savedReservation = reservations.save(reservation);

        assertThrows(
                IllegalStateException.class,
                () -> service.confirm(savedReservation.getId())
        );
    }

    @Test
    void expiredReservationReleasesInventory() {

        service.addStock("PHONE-6", 5);

        service.reserve("PHONE-6", 2, "expiry-release-key");

        var reservation = reservations.findByIdempotencyKey("expiry-release-key")
                .orElseThrow();

        reservation.setExpiresAt(
                Instant.now().minus(Duration.ofMinutes(1))
        );

        reservations.save(reservation);

        service.expireHolds();

        var stock = service.stock("PHONE-6");

        assertEquals(5, stock.getAvailable());
        assertEquals(0, stock.getReserved());

        var updatedReservation = reservations.findById(reservation.getId())
                .orElseThrow();

        assertEquals("EXPIRED", updatedReservation.getStatus());
    }

@Test
void concurrentConfirmAndCancelCannotBothChangeReservation() throws Exception {

    service.addStock("PHONE-7", 5);

    var reservation = service.reserve(
            "PHONE-7", 2, "concurrent-state-test"
    );

    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch start = new CountDownLatch(1);

    Future<String> confirm = pool.submit(() -> {
        start.await();
        try {
            return service.confirm(reservation.getId()).getStatus();
        } catch (IllegalStateException e) {
            return "REJECTED";
        }
    });

    Future<String> cancel = pool.submit(() -> {
        start.await();
        try {
            return service.cancel(reservation.getId()).getStatus();
        } catch (IllegalStateException e) {
            return "REJECTED";
        }
    });

    start.countDown();

    String confirmResult = confirm.get(10, TimeUnit.SECONDS);
    String cancelResult = cancel.get(10, TimeUnit.SECONDS);

    pool.shutdownNow();

    var finalReservation = reservations.findById(reservation.getId())
            .orElseThrow();

    assertTrue(
            "CONFIRMED".equals(finalReservation.getStatus())
            || "CANCELLED".equals(finalReservation.getStatus())
    );

    assertTrue(
            "CONFIRMED".equals(confirmResult)
            || "CANCELLED".equals(cancelResult)
    );

    var stock = service.stock("PHONE-7");

    if ("CONFIRMED".equals(finalReservation.getStatus())) {
        assertEquals(3, stock.getAvailable());
        assertEquals(2, stock.getReserved());
    } else {
        assertEquals(5, stock.getAvailable());
        assertEquals(0, stock.getReserved());
    }
}

@Test
void concurrentRequestsWithSameIdempotencyKeyReserveOnlyOnce()
        throws Exception {

    service.addStock("PHONE-8", 10);

    int requestCount = 20;

    ExecutorService pool =
            Executors.newFixedThreadPool(requestCount);

    CountDownLatch start = new CountDownLatch(1);

    var tasks = new java.util.ArrayList<Future<Long>>();

    for (int i = 0; i < requestCount; i++) {

        tasks.add(pool.submit(() -> {

            start.await();

            var reservation = service.reserve(
                    "PHONE-8",
                    2,
                    "same-concurrent-key"
            );

            return reservation.getId();
        }));
    }

    start.countDown();

    java.util.Set<Long> reservationIds =
            new java.util.HashSet<>();

    for (var task : tasks) {
        reservationIds.add(task.get(20, TimeUnit.SECONDS));
    }

    pool.shutdownNow();

    assertEquals(1, reservationIds.size());

    var stock = service.stock("PHONE-8");

    assertEquals(8, stock.getAvailable());
    assertEquals(2, stock.getReserved());

    assertEquals(1, reservations.count());
}


}
