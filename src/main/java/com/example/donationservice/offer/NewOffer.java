package com.example.donationservice.offer;

import java.time.Instant;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record NewOffer(
        @NotBlank String title,
        @Positive int quantity,
        @NotBlank String category,
        @NotNull @Future Instant goodUntil) {
}
