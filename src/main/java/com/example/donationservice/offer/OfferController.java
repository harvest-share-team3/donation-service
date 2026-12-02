package com.example.donationservice.offer;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("offers")
public class OfferController {

    private final OfferService service;

    public OfferController(OfferService service) {
        this.service = service;
    }

    @GetMapping
    public List<Offer> open() {
        return service.openOffers();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Offer post(@Valid @RequestBody NewOffer request, @AuthenticationPrincipal Jwt jwt) {
        return service.post(request, jwt.getClaimAsString("preferred_username"));
    }

    @PostMapping("{id}/claim")
    public Offer claim(@PathVariable long id, @AuthenticationPrincipal Jwt jwt) {
        return service.claim(id, jwt.getClaimAsString("preferred_username"));
    }
}
