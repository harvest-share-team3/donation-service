package com.example.donationservice.offer;

import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OfferService {

    private final OfferRepository repository;
    private final ApplicationEventPublisher events;

    public OfferService(OfferRepository repository, ApplicationEventPublisher events) {
        this.repository = repository;
        this.events = events;
    }

    public List<Offer> openOffers() {
        return repository.findByStatusOrderByGoodUntil(OfferStatus.OPEN);
    }

    @Transactional
    public Offer post(NewOffer request, String donor) {
        var offer = repository.save(Offer.post(request.title(), request.quantity(),
                request.category(), request.goodUntil(), donor));
        events.publishEvent(new OfferPosted(UUID.randomUUID(), offer.id(), offer.title(),
                offer.quantity(), offer.category(), offer.goodUntil(), offer.donor()));
        return offer;
    }

    @Transactional
    public Offer claim(long id, String volunteer) {
        if (repository.claim(id, volunteer) == 0) {
            var offer = repository.findById(id).orElseThrow(() -> new OfferNotFoundException(id));
            throw new OfferNotClaimableException(offer);
        }
        var claimed = repository.findById(id).orElseThrow();
        events.publishEvent(new OfferClaimed(UUID.randomUUID(), claimed.id(), volunteer, claimed.goodUntil()));
        return claimed;
    }
}
