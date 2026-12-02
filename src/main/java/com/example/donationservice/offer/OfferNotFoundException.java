package com.example.donationservice.offer;

public class OfferNotFoundException extends RuntimeException {

    public OfferNotFoundException(long id) {
        super("Offer " + id + " was not found");
    }
}
