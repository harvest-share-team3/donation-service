package com.example.donationservice.matching;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MatchingClientTests {

    MockWebServer server;
    MatchingClient client;

    @BeforeEach
    void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        client = new MatchingClient(RestClient.builder().baseUrl(server.url("/").toString()).build());
    }

    @AfterEach
    void tearDown() throws IOException {
        SecurityContextHolder.clearContext();
        server.shutdown();
    }

    @Test
    void whenShelterIsLoggedInThenTheirTokenIsRelayed() throws Exception {
        var jwt = Jwt.withTokenValue("shelter-token")
                .header("alg", "none")
                .subject("sam-id")
                .claim("preferred_username", "sam")
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        server.enqueue(json("""
                {"shelter": "sam", "category": "bakery", "eligible": true}
                """));

        relayingClient().isEligible("sam", "bakery");

        assertThat(server.takeRequest().getHeader(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer shelter-token");
    }

    @Test
    void whenNobodyIsLoggedInThenNoTokenIsSent() throws Exception {
        server.enqueue(json("""
                {"shelter": "sam", "category": "bakery", "eligible": true}
                """));

        relayingClient().isEligible("sam", "bakery");

        assertThat(server.takeRequest().getHeader(HttpHeaders.AUTHORIZATION)).isNull();
    }

    @Test
    void whenMatchingRejectsTheTokenThenClientErrorPropagates() {
        server.enqueue(new MockResponse().setResponseCode(401));

        assertThatThrownBy(() -> client.isEligible("sam", "bakery"))
                .isInstanceOf(HttpClientErrorException.Unauthorized.class);
    }

    @Test
    void whenMatchingSaysEligibleThenTrue() throws Exception {
        server.enqueue(json("""
                {"shelter": "sam", "category": "bakery", "eligible": true}
                """));

        assertThat(client.isEligible("sam", "bakery")).isTrue();

        var request = server.takeRequest();
        assertThat(request.getPath()).isEqualTo("/shelters/sam/eligibility?category=bakery");
    }

    @Test
    void whenMatchingSaysNotEligibleThenFalse() {
        server.enqueue(json("""
                {"shelter": "sam", "category": "dairy", "eligible": false}
                """));

        assertThat(client.isEligible("sam", "dairy")).isFalse();
    }

    @Test
    void whenShelterIsUnknownThenFalse() {
        server.enqueue(new MockResponse().setResponseCode(404));

        assertThat(client.isEligible("nobody", "bakery")).isFalse();
    }

    @Test
    void whenMatchingFailsThenServerErrorPropagates() {
        server.enqueue(new MockResponse().setResponseCode(500));

        assertThatThrownBy(() -> client.isEligible("sam", "bakery"))
                .isInstanceOf(HttpServerErrorException.class);
    }

    private MatchingClient relayingClient() {
        var properties = new MatchingProperties(URI.create(server.url("/").toString()),
                Duration.ofSeconds(1), Duration.ofSeconds(2));
        return new MatchingClient(new MatchingClientConfig().matchingRestClient(RestClient.builder(), properties));
    }

    private static MockResponse json(String body) {
        return new MockResponse()
                .setHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .setBody(body);
    }
}
