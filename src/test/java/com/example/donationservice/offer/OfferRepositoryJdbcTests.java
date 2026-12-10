package com.example.donationservice.offer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.jdbc.DataJdbcTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class OfferRepositoryJdbcTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Autowired
    OfferRepository repository;

    @Autowired
    JdbcAggregateTemplate jdbc;

    @Test
    void whenAcceptOpenOfferThenOneRowChanges() {
        var offer = jdbc.insert(open("Bread", 1));

        assertThat(repository.accept(offer.id(), "sam", "sam-id")).isEqualTo(1);

        var accepted = repository.findById(offer.id()).orElseThrow();
        assertThat(accepted.status()).isEqualTo(OfferStatus.ACCEPTED);
        assertThat(accepted.acceptedBy()).isEqualTo("sam");
        assertThat(accepted.acceptedById()).isEqualTo("sam-id");
        assertThat(accepted.version()).isEqualTo(offer.version() + 1);
    }

    @Test
    void whenAcceptAcceptedOfferThenNothingChanges() {
        var offer = jdbc.insert(open("Bread", 1));
        repository.accept(offer.id(), "sam", "sam-id");

        assertThat(repository.accept(offer.id(), "hope-house", "hope-house-id")).isEqualTo(0);

        assertThat(repository.findById(offer.id()).orElseThrow().acceptedBy()).isEqualTo("sam");
    }

    @Test
    void whenAcceptOverdueOfferThenNothingChanges() {
        var offer = jdbc.insert(overdue("Old bread"));

        assertThat(repository.accept(offer.id(), "sam", "sam-id")).isEqualTo(0);
    }

    @Test
    void whenClaimAcceptedOfferThenOneRowChanges() {
        var offer = jdbc.insert(open("Bread", 1));
        repository.accept(offer.id(), "sam", "sam-id");

        assertThat(repository.claim(offer.id(), "vera")).isEqualTo(1);

        var claimed = repository.findById(offer.id()).orElseThrow();
        assertThat(claimed.status()).isEqualTo(OfferStatus.CLAIMED);
        assertThat(claimed.claimedBy()).isEqualTo("vera");
        assertThat(claimed.acceptedBy()).isEqualTo("sam");
        assertThat(claimed.version()).isEqualTo(offer.version() + 2);
    }

    @Test
    void whenClaimOpenOfferThenNothingChanges() {
        var offer = jdbc.insert(open("Bread", 1));

        assertThat(repository.claim(offer.id(), "vera")).isEqualTo(0);

        assertThat(repository.findById(offer.id()).orElseThrow().status()).isEqualTo(OfferStatus.OPEN);
    }

    @Test
    void whenClaimClaimedOfferThenNothingChanges() {
        var offer = jdbc.insert(open("Bread", 1));
        repository.accept(offer.id(), "sam", "sam-id");
        repository.claim(offer.id(), "vera");

        assertThat(repository.claim(offer.id(), "victor")).isEqualTo(0);

        assertThat(repository.findById(offer.id()).orElseThrow().claimedBy()).isEqualTo("vera");
    }

    @Test
    void whenClaimUnknownOfferThenNothingChanges() {
        assertThat(repository.claim(999, "vera")).isEqualTo(0);
    }

    @Test
    void whenFindOpenThenMostUrgentFirstAndAcceptedLeftOut() {
        var later = jdbc.insert(open("Soup", 3));
        var sooner = jdbc.insert(open("Bread", 1));
        var taken = jdbc.insert(open("Apples", 2));
        repository.accept(taken.id(), "sam", "sam-id");

        var open = repository.findByStatusOrderByGoodUntil(OfferStatus.OPEN);

        assertThat(open).extracting(Offer::id).containsExactly(sooner.id(), later.id());
    }

    @Test
    void whenFindByDonorThenOnlyTheirOffers() {
        var mine = jdbc.insert(open("Bread", 1));
        jdbc.insert(Offer.post("Soup", 5, "prepared", Instant.now().plus(2, ChronoUnit.HOURS), "dana", "dana-id"));

        assertThat(repository.findByDonorOrderByGoodUntilDesc("david"))
                .extracting(Offer::id)
                .containsExactly(mine.id());
    }

    @Test
    void whenExpireOverdueThenOnlyPastOffersExpire() {
        var stale = jdbc.insert(overdue("Old bread"));
        var fresh = jdbc.insert(open("Bread", 1));

        assertThat(repository.expireOverdue()).isEqualTo(1);

        assertThat(repository.findById(stale.id()).orElseThrow().status()).isEqualTo(OfferStatus.EXPIRED);
        assertThat(repository.findById(fresh.id()).orElseThrow().status()).isEqualTo(OfferStatus.OPEN);
    }

    private static Offer open(String title, int hoursLeft) {
        return Offer.post(title, 10, "bakery", Instant.now().plus(hoursLeft, ChronoUnit.HOURS), "david", "david-id");
    }

    private static Offer overdue(String title) {
        return Offer.post(title, 1, "bakery", Instant.now().minus(1, ChronoUnit.HOURS), "david", "david-id");
    }
}
