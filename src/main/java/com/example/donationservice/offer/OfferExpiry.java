package com.example.donationservice.offer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OfferExpiry {

    private static final Logger log = LoggerFactory.getLogger(OfferExpiry.class);

    private final OfferRepository repository;

    public OfferExpiry(OfferRepository repository) {
        this.repository = repository;
    }

    @Scheduled(fixedDelayString = "${harvestshare.offers.expiry-check:PT1M}")
    public void expireOverdue() {
        int expired = repository.expireOverdue();
        if (expired > 0) {
            log.info("Expired {} overdue offers", expired);
        }
    }
}
