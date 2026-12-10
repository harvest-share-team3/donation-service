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

    public List<Offer> byStatus(OfferStatus status) {
        return repository.findByStatusOrderByGoodUntil(status);
    }

    public Offer find(long id) {
        return repository.findById(id).orElseThrow(() -> new OfferNotFoundException(id));
    }

    public List<Offer> postedBy(String donor) {
        return repository.findByDonorOrderByGoodUntilDesc(donor);
    }

    @Transactional
    public Offer post(NewOffer request, String donor, String donorId) {
        var offer = repository.save(Offer.post(request.title(), request.quantity(),
                request.category(), request.goodUntil(), donor, donorId));
        events.publishEvent(new OfferPosted(UUID.randomUUID(), offer.id(), offer.title(),
                offer.quantity(), offer.category(), offer.goodUntil(), offer.donor()));
        return offer;
    }

    @Transactional
    public Offer claim(long id, String volunteer) {
        if (repository.claim(id, volunteer) == 0) {
            throw new OfferNotClaimableException(find(id));
        }
        var claimed = repository.findById(id).orElseThrow();
        events.publishEvent(new OfferClaimed(UUID.randomUUID(), claimed.id(), volunteer, claimed.goodUntil()));
        return claimed;
    }
}
