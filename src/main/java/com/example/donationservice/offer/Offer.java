package com.example.donationservice.offer;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;

public record Offer(
        @Id Long id,
        String title,
        int quantity,
        String category,
        Instant goodUntil,
        OfferStatus status,
        String donor,
        String donorId,
        String acceptedBy,
        String acceptedById,
        String claimedBy,
        @Version int version) {

    public static Offer post(String title, int quantity, String category, Instant goodUntil,
                             String donor, String donorId) {
        return new Offer(null, title, quantity, category, goodUntil, OfferStatus.OPEN,
                donor, donorId, null, null, null, 0);
    }

    public boolean overdue() {
        return !goodUntil.isAfter(Instant.now());
    }
}
