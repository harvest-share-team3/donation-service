package com.example.donationservice.matching;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "resilience4j.retry.instances.matching.wait-duration=10ms",
        "resilience4j.circuitbreaker.instances.matching.minimum-number-of-calls=3",
        "resilience4j.circuitbreaker.instances.matching.sliding-window-size=3",
        "harvestshare.matching.read-timeout=300ms"
})
@Testcontainers
class MatchingClientResilienceTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbitmq = new RabbitMQContainer("rabbitmq:4-management");

    static MockWebServer matching = new MockWebServer();

    @MockitoBean
    JwtDecoder jwtDecoder;

    @Autowired
    MatchingClient client;

    @Autowired
    CircuitBreakerRegistry circuitBreakers;

    @DynamicPropertySource
    static void matchingUrl(DynamicPropertyRegistry registry) throws IOException {
        matching.start();
        registry.add("harvestshare.matching.url", () -> matching.url("/").toString());
    }

    @AfterAll
    static void stopMatching() throws IOException {
        matching.shutdown();
    }

    @BeforeEach
    void resetCircuit() {
        circuitBreakers.circuitBreaker("matching").reset();
    }

    @Test
    void whenMatchingFailsOnceThenRetrySucceeds() {
        int before = matching.getRequestCount();
        matching.enqueue(new MockResponse().setResponseCode(503));
        matching.enqueue(new MockResponse()
                .setHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .setBody("{\"shelter\":\"sam\",\"category\":\"bakery\",\"eligible\":true}"));

        assertThat(client.isEligible("sam", "bakery")).isTrue();
        assertThat(matching.getRequestCount() - before).isEqualTo(2);
    }

    @Test
    void whenMatchingIsTooSlowThenEveryAttemptTimesOutAndCallFails() {
        int before = matching.getRequestCount();
        for (int i = 0; i < 3; i++) {
            matching.enqueue(new MockResponse()
                    .setHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .setBody("{\"shelter\":\"sam\",\"category\":\"bakery\",\"eligible\":true}")
                    .setHeadersDelay(2, TimeUnit.SECONDS));
        }

        assertThatThrownBy(() -> client.isEligible("sam", "bakery"))
                .isInstanceOf(MatchingUnavailableException.class);
        assertThat(matching.getRequestCount() - before).isEqualTo(3);
    }

    @Test
    void whenMatchingKeepsFailingThenCircuitOpensAndFailsFast() {
        for (int i = 0; i < 3; i++) {
            matching.enqueue(new MockResponse().setResponseCode(500));
        }

        assertThatThrownBy(() -> client.isEligible("sam", "bakery"))
                .isInstanceOf(MatchingUnavailableException.class);
        assertThat(circuitBreakers.circuitBreaker("matching").getState()).isEqualTo(CircuitBreaker.State.OPEN);

        int before = matching.getRequestCount();
        assertThatThrownBy(() -> client.isEligible("sam", "bakery"))
                .isInstanceOf(MatchingUnavailableException.class);
        assertThat(matching.getRequestCount()).isEqualTo(before);
    }
}
