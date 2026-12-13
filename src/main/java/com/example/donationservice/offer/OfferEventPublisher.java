package com.example.donationservice.offer;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class OfferEventPublisher {

    private static final Logger log =
            LoggerFactory.getLogger(OfferEventPublisher.class);

    private final StreamBridge streamBridge;

    public OfferEventPublisher(StreamBridge streamBridge)
    {
        this.streamBridge = streamBridge;
    }

    @TransactionalEventListener
    void on(OfferPosted event) {
        send("offerPosted-out-0", event);
    }

    @TransactionalEventListener
    void on(DeliveryRequested event) {
        send("deliveryRequested-out-0", event);
    }

    @TransactionalEventListener
    void on(OfferClaimed event) {
        send("offerClaimed-out-0", event);
    }

    private void send(String binding, Object event) {
        try {
            streamBridge.send(binding, event);
        } catch (RuntimeException e) {
            log.error("Could not publish {} to {}", event, binding, e);
        }
    }
}
