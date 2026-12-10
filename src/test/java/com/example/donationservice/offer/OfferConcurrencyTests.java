package com.example.donationservice.offer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import com.example.donationservice.matching.MatchingClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

@SpringBootTest
@Testcontainers
class OfferConcurrencyTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbitmq = new RabbitMQContainer("rabbitmq:4-management");

    @MockitoBean
    JwtDecoder jwtDecoder;

    @MockitoBean
    MatchingClient matching;

    @Autowired
    OfferService service;

    @Autowired
    OfferRepository repository;

    @Test
    void whenTenVolunteersClaimAtOnceThenExactlyOneSucceeds() throws Exception {
        var offer = repository.save(Offer.post("Bread", 20, "bakery",
                Instant.now().plus(1, ChronoUnit.DAYS), "david", "david-id"));
        repository.accept(offer.id(), "sam", "sam-id");
        int volunteers = 10;
        var ready = new CountDownLatch(volunteers);
        var go = new CountDownLatch(1);
        var successes = new AtomicInteger();
        var conflicts = new AtomicInteger();

        List<Callable<Void>> claims = new ArrayList<>();
        for (int i = 0; i < volunteers; i++) {
            var volunteer = "volunteer" + i;
            claims.add(() -> {
                ready.countDown();
                go.await();
                try {
                    service.claim(offer.id(), volunteer);
                    successes.incrementAndGet();
                } catch (OfferNotClaimableException e) {
                    conflicts.incrementAndGet();
                }
                return null;
            });
        }

        try (var executor = Executors.newFixedThreadPool(volunteers)) {
            List<Future<Void>> futures = new ArrayList<>();
            for (var claim : claims) {
                futures.add(executor.submit(claim));
            }
            ready.await();
            go.countDown();
            for (var future : futures) {
                future.get();
            }
        }

        assertThat(successes.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(volunteers - 1);
        var claimed = repository.findById(offer.id()).orElseThrow();
        assertThat(claimed.status()).isEqualTo(OfferStatus.CLAIMED);
        assertThat(claimed.claimedBy()).startsWith("volunteer");
    }

    @Test
    void whenTenSheltersAcceptAtOnceThenExactlyOneSucceeds() throws Exception {
        given(matching.isEligible(anyString(), anyString())).willReturn(true);
        var offer = repository.save(Offer.post("Soup", 12, "prepared",
                Instant.now().plus(1, ChronoUnit.DAYS), "david", "david-id"));
        int shelters = 10;
        var ready = new CountDownLatch(shelters);
        var go = new CountDownLatch(1);
        var successes = new AtomicInteger();
        var conflicts = new AtomicInteger();

        try (var executor = Executors.newFixedThreadPool(shelters)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < shelters; i++) {
                var shelter = "shelter" + i;
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    go.await();
                    try {
                        service.accept(offer.id(), shelter, shelter + "-id");
                        successes.incrementAndGet();
                    } catch (OfferNotAcceptableException e) {
                        conflicts.incrementAndGet();
                    }
                    return null;
                }));
            }
            ready.await();
            go.countDown();
            for (var future : futures) {
                future.get();
            }
        }

        assertThat(successes.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(shelters - 1);
        assertThat(repository.findById(offer.id()).orElseThrow().status()).isEqualTo(OfferStatus.ACCEPTED);
    }
}
