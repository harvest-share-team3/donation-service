package com.example.donationservice.offer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class OfferServiceTests {

    private static final Instant TOMORROW = Instant.now().plus(1, ChronoUnit.DAYS);

    OfferRepository repository = mock(OfferRepository.class);
    ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    OfferService service = new OfferService(repository, events);

    @Test
    void whenDonorPostsThenOfferPostedIsPublished() {
        var request = new NewOffer("Bread", 20, "bakery", TOMORROW);
        given(repository.save(any(Offer.class))).willReturn(offer(OfferStatus.OPEN, null));

        var posted = service.post(request, "david", "david-id");

        assertThat(posted.id()).isEqualTo(1L);
        verify(events).publishEvent(argThat((Object event) -> event instanceof OfferPosted offerPosted
                && offerPosted.offerId().equals(1L)
                && offerPosted.donor().equals("david")
                && offerPosted.category().equals("bakery")));
    }

    @Test
    void whenFindUnknownOfferThenNotFound() {
        given(repository.findById(7L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.find(7L))
                .isInstanceOf(OfferNotFoundException.class)
                .hasMessage("Offer 7 was not found");
    }

    @Test
    void whenClaimFailsThenNoEventIsPublished() {
        given(repository.claim(1L, "vera")).willReturn(0);
        given(repository.findById(1L)).willReturn(Optional.of(offer(OfferStatus.CLAIMED, "victor")));

        assertThatThrownBy(() -> service.claim(1L, "vera"))
                .isInstanceOf(OfferNotClaimableException.class);
        verify(events, never()).publishEvent(any(Object.class));
    }

    private static Offer offer(OfferStatus status, String claimedBy) {
        return new Offer(1L, "Bread", 20, "bakery", TOMORROW, status, "david", "david-id", null, null, claimedBy, 1);
    }
}
