
package com.swati.portfolio.flashguard.service;

import com.swati.portfolio.flashguard.domain.*;
import com.swati.portfolio.flashguard.repo.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Instant;
import java.time.Duration;
import java.util.*;

@Service
public class FlashSaleService {

    private final InventoryRepository inventory;
    private final ReservationRepository reservations;

    public FlashSaleService(
            InventoryRepository inventory,
            ReservationRepository reservations) {
        this.inventory = inventory;
        this.reservations = reservations;
    }

    @Transactional
    public InventoryItem addStock(String sku, int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("quantity must be positive");
        }

        return inventory.save(new InventoryItem(sku, quantity));
    }

    @Transactional(readOnly = true)
    public InventoryItem stock(String sku) {
        return inventory.findBySku(sku)
                .orElseThrow(() -> new NoSuchElementException("Unknown SKU: " + sku));
    }

    @Transactional
    public Reservation reserve(String sku, int quantity, String key) {

        if (quantity < 1 || quantity > 20) {
            throw new IllegalArgumentException("quantity must be between 1 and 20");
        }

        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Idempotency-Key is required");
        }

        Optional<Reservation> prior = reservations.findByIdempotencyKey(key);

        if (prior.isPresent()) {
            Reservation existing = prior.get();

            if (!existing.getSku().equals(sku)
                    || existing.getQuantity() != quantity) {
                throw new IllegalArgumentException(
                        "Idempotency key already used with a different request"
                );
            }

            return existing;
        }

        if (inventory.reserve(sku, quantity) != 1) {
            throw new IllegalStateException("Insufficient inventory or unknown SKU");
        }

        return reservations.save(
                new Reservation(
                        sku,
                        quantity,
                        key,
                        Instant.now().plus(Duration.ofMinutes(5))
                )
        );
    }

    @Transactional
    public Reservation confirm(Long id) {

        Reservation reservation = reservations.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("Reservation not found"));

        if ("CONFIRMED".equals(reservation.getStatus())) {
            return reservation;
        }

        if (!"HELD".equals(reservation.getStatus())
                || reservation.getExpiresAt().isBefore(Instant.now())) {
            throw new IllegalStateException("Reservation is not active");
        }

        reservation.setStatus("CONFIRMED");

        return reservation;
    }

    @Transactional
    public Reservation cancel(Long id) {

        Reservation reservation = reservations.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("Reservation not found"));

        if ("HELD".equals(reservation.getStatus())) {

            int released = inventory.release(
                    reservation.getSku(),
                    reservation.getQuantity()
            );

            if (released == 1) {
                reservation.setStatus("CANCELLED");
            }
        }

        return reservation;
    }

    @Scheduled(fixedDelayString = "${flashguard.expiry-scan-ms:10000}")
    @Transactional
    public void expireHolds() {

        List<Reservation> expired =
                reservations.findExpiredHoldsForUpdate(Instant.now());

        for (Reservation reservation : expired) {

            int released = inventory.release(
                    reservation.getSku(),
                    reservation.getQuantity()
            );

            if (released == 1) {
                reservation.setStatus("EXPIRED");
            }
        }
    }
}
