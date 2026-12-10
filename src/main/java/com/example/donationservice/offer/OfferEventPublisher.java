package com.example.donationservice.offer;

import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class OfferEventPublisher {

    private final StreamBridge streamBridge;

    public OfferEventPublisher(StreamBridge streamBridge) {
        this.streamBridge = streamBridge;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(OfferPosted event) {
        streamBridge.send("offerPosted-out-0", event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(DeliveryRequested event) {
        streamBridge.send("deliveryRequested-out-0", event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(OfferClaimed event) {
        streamBridge.send("offerClaimed-out-0", event);
    }
}
