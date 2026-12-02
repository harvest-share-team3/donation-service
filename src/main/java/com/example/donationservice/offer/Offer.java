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
        String claimedBy,
        @Version int version) {

    public static Offer post(String title, int quantity, String category, Instant goodUntil, String donor) {
        return new Offer(null, title, quantity, category, goodUntil, OfferStatus.OPEN, donor, null, 0);
    }
}
