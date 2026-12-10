package com.example.donationservice.offer;

import java.time.Instant;
import java.util.UUID;

public record OfferPosted(
        UUID eventId,
        Long offerId,
        String title,
        int quantity,
        String category,
        Instant goodUntil,
        String donor) {
}
