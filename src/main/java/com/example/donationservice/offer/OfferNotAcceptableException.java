package com.example.donationservice.offer;

public class OfferNotAcceptableException extends RuntimeException {

    public OfferNotAcceptableException(Offer offer) {
        super(offer.status() == OfferStatus.EXPIRED || offer.overdue()
                ? "Offer " + offer.id() + " has expired"
                : "Offer " + offer.id() + " was already accepted");
    }
}
