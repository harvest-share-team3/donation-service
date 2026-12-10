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

    @Autowired
    OfferService service;

    @Autowired
    OfferRepository repository;

    @Test
    void whenTenVolunteersClaimAtOnceThenExactlyOneSucceeds() throws Exception {
        var offer = repository.save(Offer.post("Bread", 20, "bakery",
                Instant.now().plus(1, ChronoUnit.DAYS), "david", "david-id"));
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
}
