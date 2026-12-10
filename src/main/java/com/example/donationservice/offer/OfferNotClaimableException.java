package com.example.donationservice.offer;

public class OfferNotClaimableException extends RuntimeException {

    public OfferNotClaimableException(Offer offer) {
        super(reason(offer));
    }

    private static String reason(Offer offer) {
        if (offer.status() == OfferStatus.CLAIMED) {
            return "Offer " + offer.id() + " was already claimed";
        }
        if (offer.status() == OfferStatus.EXPIRED || offer.overdue()) {
            return "Offer " + offer.id() + " has expired";
        }
        return "Offer " + offer.id() + " has not been accepted by a shelter yet";
    }
}
