package com.example.donationservice.offer;

public class ShelterNotEligibleException extends RuntimeException {

    public ShelterNotEligibleException(String shelter, String category) {
        super("Shelter " + shelter + " is not eligible for " + category + " donations");
    }
}
