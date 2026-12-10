package com.example.donationservice.offer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import com.example.donationservice.matching.MatchingClient;
import com.example.donationservice.matching.MatchingUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class OfferServiceTests {

    private static final Instant TOMORROW = Instant.now().plus(1, ChronoUnit.DAYS);

    OfferRepository repository = mock(OfferRepository.class);
    ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    MatchingClient matching = mock(MatchingClient.class);
    TransactionTemplate transactions = mock(TransactionTemplate.class);
    OfferService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        given(transactions.execute(any())).willAnswer(call ->
                call.getArgument(0, TransactionCallback.class).doInTransaction(null));
        service = new OfferService(repository, events, matching, transactions);
    }

    @Test
    void whenDonorPostsThenOfferPostedIsPublished() {
        var request = new NewOffer("Bread", 20, "bakery", TOMORROW);
        given(repository.save(any(Offer.class))).willReturn(offer(OfferStatus.OPEN, null, TOMORROW));

        var posted = service.post(request, "david", "david-id");

        assertThat(posted.id()).isEqualTo(1L);
        verify(events).publishEvent(argThat((Object event) -> event instanceof OfferPosted offerPosted
                && offerPosted.offerId().equals(1L)
                && offerPosted.donor().equals("david")
                && offerPosted.category().equals("bakery")));
    }

    @Test
    void whenEligibleShelterAcceptsThenDeliveryIsRequested() {
        var open = offer(OfferStatus.OPEN, null, TOMORROW);
        var accepted = offer(OfferStatus.ACCEPTED, "sam", TOMORROW);
        given(repository.findById(1L)).willReturn(Optional.of(open), Optional.of(accepted));
        given(matching.isEligible("sam", "bakery")).willReturn(true);
        given(repository.accept(1L, "sam", "sam-id")).willReturn(1);

        var result = service.accept(1L, "sam", "sam-id");

        assertThat(result.acceptedBy()).isEqualTo("sam");
        verify(events).publishEvent(argThat((Object event) -> event instanceof DeliveryRequested request
                && request.offerId().equals(1L)
                && request.restaurantId().equals("david-id")
                && request.shelterId().equals("sam-id")
                && request.title().equals("Bread")
                && request.quantity() == 20
                && request.category().equals("bakery")
                && request.eventId() != null
                && request.createdAt() != null));
    }

    @Test
    void whenShelterIsNotEligibleThenNothingIsUpdated() {
        given(repository.findById(1L)).willReturn(Optional.of(offer(OfferStatus.OPEN, null, TOMORROW)));
        given(matching.isEligible("sam", "bakery")).willReturn(false);

        assertThatThrownBy(() -> service.accept(1L, "sam", "sam-id"))
                .isInstanceOf(ShelterNotEligibleException.class);
        verify(repository, never()).accept(anyLong(), anyString(), anyString());
    }

    @Test
    void whenOfferAlreadyAcceptedThenMatchingIsNotCalled() {
        given(repository.findById(1L)).willReturn(Optional.of(offer(OfferStatus.ACCEPTED, "hope-house", TOMORROW)));

        assertThatThrownBy(() -> service.accept(1L, "sam", "sam-id"))
                .isInstanceOf(OfferNotAcceptableException.class)
                .hasMessage("Offer 1 was already accepted");
        verify(matching, never()).isEligible(anyString(), anyString());
    }

    @Test
    void whenOfferIsOverdueThenItCannotBeAccepted() {
        given(repository.findById(1L)).willReturn(Optional.of(
                offer(OfferStatus.OPEN, null, Instant.now().minus(1, ChronoUnit.HOURS))));

        assertThatThrownBy(() -> service.accept(1L, "sam", "sam-id"))
                .isInstanceOf(OfferNotAcceptableException.class)
                .hasMessage("Offer 1 has expired");
    }

    @Test
    void whenMatchingIsDownThenAcceptFailsWithoutUpdating() {
        given(repository.findById(1L)).willReturn(Optional.of(offer(OfferStatus.OPEN, null, TOMORROW)));
        given(matching.isEligible("sam", "bakery"))
                .willThrow(new MatchingUnavailableException(new RuntimeException("connection refused")));

        assertThatThrownBy(() -> service.accept(1L, "sam", "sam-id"))
                .isInstanceOf(MatchingUnavailableException.class);
        verify(repository, never()).accept(anyLong(), anyString(), anyString());
    }

    @Test
    void whenAnotherShelterWinsTheRaceThenConflict() {
        var open = offer(OfferStatus.OPEN, null, TOMORROW);
        var taken = offer(OfferStatus.ACCEPTED, "hope-house", TOMORROW);
        given(repository.findById(1L)).willReturn(Optional.of(open), Optional.of(taken));
        given(matching.isEligible("sam", "bakery")).willReturn(true);
        given(repository.accept(1L, "sam", "sam-id")).willReturn(0);

        assertThatThrownBy(() -> service.accept(1L, "sam", "sam-id"))
                .isInstanceOf(OfferNotAcceptableException.class);
        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void whenClaimedThenEventCarriesTheShelter() {
        given(repository.claim(1L, "vera")).willReturn(1);
        given(repository.findById(1L)).willReturn(Optional.of(
                new Offer(1L, "Bread", 20, "bakery", TOMORROW, OfferStatus.CLAIMED, "david", "david-id", "sam", "sam-id", "vera", 3)));

        service.claim(1L, "vera");

        verify(events).publishEvent(argThat((Object event) -> event instanceof OfferClaimed claimed
                && claimed.shelter().equals("sam") && claimed.volunteer().equals("vera")));
    }

    private static Offer offer(OfferStatus status, String acceptedBy, Instant goodUntil) {
        return new Offer(1L, "Bread", 20, "bakery", goodUntil, status, "david", "david-id", acceptedBy, acceptedBy == null ? null : acceptedBy + "-id", null, 1);
    }
}
