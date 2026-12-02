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
    void whenClaimOpenOfferThenOneRowChanges() {
        var offer = jdbc.insert(open("Bread", 1));

        assertThat(repository.claim(offer.id(), "vera")).isEqualTo(1);

        var claimed = repository.findById(offer.id()).orElseThrow();
        assertThat(claimed.status()).isEqualTo(OfferStatus.CLAIMED);
        assertThat(claimed.claimedBy()).isEqualTo("vera");
        assertThat(claimed.version()).isEqualTo(offer.version() + 1);
    }

    @Test
    void whenClaimClaimedOfferThenNothingChanges() {
        var offer = jdbc.insert(open("Bread", 1));
        repository.claim(offer.id(), "vera");

        assertThat(repository.claim(offer.id(), "victor")).isEqualTo(0);

        assertThat(repository.findById(offer.id()).orElseThrow().claimedBy()).isEqualTo("vera");
    }

    @Test
    void whenClaimExpiredOfferThenNothingChanges() {
        var offer = jdbc.insert(new Offer(null, "Old bread", 1, "bakery",
                Instant.now().minus(1, ChronoUnit.HOURS), OfferStatus.OPEN, "david", null, 0));

        assertThat(repository.claim(offer.id(), "vera")).isEqualTo(0);

        assertThat(repository.findById(offer.id()).orElseThrow().status()).isEqualTo(OfferStatus.OPEN);
    }

    @Test
    void whenClaimUnknownOfferThenNothingChanges() {
        assertThat(repository.claim(999, "vera")).isEqualTo(0);
    }

    @Test
    void whenFindOpenThenMostUrgentFirstAndClaimedLeftOut() {
        var later = jdbc.insert(open("Soup", 3));
        var sooner = jdbc.insert(open("Bread", 1));
        var taken = jdbc.insert(open("Apples", 2));
        repository.claim(taken.id(), "vera");

        var open = repository.findByStatusOrderByGoodUntil(OfferStatus.OPEN);

        assertThat(open).extracting(Offer::id).containsExactly(sooner.id(), later.id());
    }

    private static Offer open(String title, int hoursLeft) {
        return Offer.post(title, 10, "bakery", Instant.now().plus(hoursLeft, ChronoUnit.HOURS), "david");
    }
}
