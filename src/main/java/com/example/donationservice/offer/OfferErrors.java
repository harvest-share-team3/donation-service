package com.example.donationservice.offer;

import com.example.donationservice.matching.MatchingUnavailableException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class OfferErrors {

    @ExceptionHandler(OfferNotFoundException.class)
    ProblemDetail notFound(OfferNotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(OfferNotClaimableException.class)
    ProblemDetail notClaimable(OfferNotClaimableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(OfferNotAcceptableException.class)
    ProblemDetail notAcceptable(OfferNotAcceptableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(ShelterNotEligibleException.class)
    ProblemDetail notEligible(ShelterNotEligibleException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    }

    @ExceptionHandler(MatchingUnavailableException.class)
    ProblemDetail matchingDown(MatchingUnavailableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }
}
