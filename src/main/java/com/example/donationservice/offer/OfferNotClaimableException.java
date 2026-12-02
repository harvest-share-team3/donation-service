package com.example.donationservice.offer;

public class OfferNotClaimableException extends RuntimeException {

    public OfferNotClaimableException(Offer offer) {
        super(offer.status() == OfferStatus.CLAIMED
                ? "Offer " + offer.id() + " was already claimed"
                : "Offer " + offer.id() + " has expired");
    }
}
