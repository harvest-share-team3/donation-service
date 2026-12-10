package com.example.donationservice.offer;

import java.time.Instant;
import java.util.UUID;

public record DeliveryRequested(
        UUID eventId,
        Long offerId,
        String restaurantId,
        String shelterId,
        String title,
        int quantity,
        String category,
        Instant createdAt) {
}
