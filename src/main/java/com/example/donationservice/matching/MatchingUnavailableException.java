package com.example.donationservice.matching;

public class MatchingUnavailableException extends RuntimeException {

    public MatchingUnavailableException(Throwable cause) {
        super("Matching service is unavailable, please try again shortly", cause);
    }
}
