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

    private static final Logger log = LoggerFactory.getLogger(OfferEventPublisher.class);

    private final StreamBridge streamBridge;

    public OfferEventPublisher(StreamBridge streamBridge) {
        this.streamBridge = streamBridge;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(OfferPosted event) {
        send("offerPosted-out-0", event.eventId(), event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(DeliveryRequested event) {
        send("deliveryRequested-out-0", event.eventId(), event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(OfferClaimed event) {
        send("offerClaimed-out-0", event.eventId(), event);
    }

    private void send(String binding, UUID eventId, Object event) {
        try {
            if (!streamBridge.send(binding, event)) {
                log.error("Broker did not accept event {} on {}", eventId, binding);
            }
        } catch (RuntimeException e) {
            log.error("Could not publish event {} on {}", eventId, binding, e);
        }
    }
}
