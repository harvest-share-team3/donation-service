package com.example.donationservice.offer;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.messaging.MessageDeliveryException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class OfferEventPublisherTests {

    StreamBridge streamBridge = mock(StreamBridge.class);
    OfferEventPublisher publisher = new OfferEventPublisher(streamBridge);

    DeliveryRequested delivery = new DeliveryRequested(UUID.randomUUID(), 1L, "david-id", "sam-id",
            "Bread", 20, "bakery", Instant.now());

    @Test
    void whenDeliveryRequestedThenSentToDeliveryBinding() {
        given(streamBridge.send(anyString(), any())).willReturn(true);

        publisher.on(delivery);

        verify(streamBridge).send(eq("deliveryRequested-out-0"), eq(delivery));
    }

    @Test
    void whenOfferPostedThenSentToOfferPostedBinding() {
        var posted = new OfferPosted(UUID.randomUUID(), 1L, "Bread", 20, "bakery", Instant.now(), "david");
        given(streamBridge.send(anyString(), any())).willReturn(true);

        publisher.on(posted);

        verify(streamBridge).send(eq("offerPosted-out-0"), eq(posted));
    }

    @Test
    void whenOfferClaimedThenSentToOfferClaimedBinding() {
        var claimed = new OfferClaimed(UUID.randomUUID(), 1L, "vera", Instant.now(), "sam");
        given(streamBridge.send(anyString(), any())).willReturn(true);

        publisher.on(claimed);

        verify(streamBridge).send(eq("offerClaimed-out-0"), eq(claimed));
    }

    @Test
    void whenBrokerIsDownThenAcceptStillSucceeds() {
        given(streamBridge.send(anyString(), any()))
                .willThrow(new MessageDeliveryException("connection refused"));

        assertThatCode(() -> publisher.on(delivery)).doesNotThrowAnyException();
    }

    @Test
    void whenBrokerRejectsTheMessageThenNothingIsThrown() {
        given(streamBridge.send(anyString(), any())).willReturn(false);

        assertThatCode(() -> publisher.on(delivery)).doesNotThrowAnyException();
    }
}
