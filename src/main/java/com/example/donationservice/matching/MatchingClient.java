package com.example.donationservice.matching;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class MatchingClient {

    private static final Logger log = LoggerFactory.getLogger(MatchingClient.class);

    private final RestClient restClient;

    public MatchingClient(RestClient matchingRestClient) {
        this.restClient = matchingRestClient;
    }

    @Retry(name = "matching", fallbackMethod = "unavailable")
    @CircuitBreaker(name = "matching")
    public boolean isEligible(String shelter, String category) {
        try {
            var eligibility = restClient.get()
                    .uri("/shelters/{shelter}/eligibility?category={category}", shelter, category)
                    .retrieve()
                    .body(Eligibility.class);
            return eligibility != null && eligibility.eligible();
        } catch (HttpClientErrorException.NotFound e) {
            return false;
        }
    }

    boolean unavailable(String shelter, String category, Exception e) {
        log.warn("Eligibility check for {} failed: {}", shelter, e.toString());
        throw new MatchingUnavailableException(e);
    }
}
