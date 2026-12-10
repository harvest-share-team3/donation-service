package com.example.donationservice.offer;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.example.donationservice.matching.MatchingClient;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class OfferService {

    private final OfferRepository repository;
    private final ApplicationEventPublisher events;
    private final MatchingClient matching;
    private final TransactionTemplate transactions;

    public OfferService(OfferRepository repository, ApplicationEventPublisher events,
                        MatchingClient matching, TransactionTemplate transactions) {
        this.repository = repository;
        this.events = events;
        this.matching = matching;
        this.transactions = transactions;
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

    public Offer accept(long id, String shelter, String shelterId) {
        var offer = find(id);
        if (offer.status() != OfferStatus.OPEN || offer.overdue()) {
            throw new OfferNotAcceptableException(offer);
        }
        if (!matching.isEligible(shelter, offer.category())) {
            throw new ShelterNotEligibleException(shelter, offer.category());
        }
        return transactions.execute(tx -> {
            if (repository.accept(id, shelter, shelterId) == 0) {
                throw new OfferNotAcceptableException(find(id));
            }
            var accepted = find(id);
            events.publishEvent(new DeliveryRequested(UUID.randomUUID(), accepted.id(),
                    accepted.donorId(), shelterId, accepted.title(), accepted.quantity(),
                    accepted.category(), Instant.now()));
            return accepted;
        });
    }

    @Transactional
    public Offer claim(long id, String volunteer) {
        if (repository.claim(id, volunteer) == 0) {
            throw new OfferNotClaimableException(find(id));
        }
        var claimed = repository.findById(id).orElseThrow();
        events.publishEvent(new OfferClaimed(UUID.randomUUID(), claimed.id(), volunteer,
                claimed.goodUntil(), claimed.acceptedBy()));
        return claimed;
    }
}
