package com.example.donationservice.offer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import com.example.donationservice.config.SecurityConfig;
import com.example.donationservice.matching.MatchingUnavailableException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OfferController.class)
@Import(SecurityConfig.class)
class OfferControllerTests {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper json;

    @MockitoBean
    OfferService service;

    @MockitoBean
    JwtDecoder jwtDecoder;

    private static final Instant TOMORROW = Instant.now().plus(1, ChronoUnit.DAYS);
    private static final Offer BREAD = new Offer(1L, "Bread", 20, "bakery", TOMORROW, OfferStatus.OPEN, "david", "david-id", null, null, null, 1);

    @Test
    void whenGetOffersAuthenticatedThen200() throws Exception {
        given(service.byStatus(OfferStatus.OPEN)).willReturn(List.of(BREAD));

        mockMvc.perform(get("/offers").with(volunteer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Bread"));
    }

    @Test
    void whenGetOffersUnauthenticatedThen401() throws Exception {
        mockMvc.perform(get("/offers"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void whenPostAsDonorThen201() throws Exception {
        var request = new NewOffer("Bread", 20, "bakery", TOMORROW);
        given(service.post(any(), eq("david"), eq("david-id"))).willReturn(BREAD);

        mockMvc.perform(post("/offers").with(donor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.donor").value("david"))
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void whenPostAsVolunteerThen403() throws Exception {
        var request = new NewOffer("Bread", 20, "bakery", TOMORROW);

        mockMvc.perform(post("/offers").with(volunteer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void whenPostUnauthenticatedThen401() throws Exception {
        var request = new NewOffer("Bread", 20, "bakery", TOMORROW);

        mockMvc.perform(post("/offers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void whenPostWithZeroQuantityThen400ProblemDetail() throws Exception {
        var request = new NewOffer("Bread", 0, "bakery", TOMORROW);

        mockMvc.perform(post("/offers").with(donor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void whenPostWithPastGoodUntilThen400() throws Exception {
        var request = new NewOffer("Bread", 20, "bakery", Instant.now().minus(1, ChronoUnit.HOURS));

        mockMvc.perform(post("/offers").with(donor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void whenGetAcceptedOffersThenFilteredByStatus() throws Exception {
        var accepted = new Offer(1L, "Bread", 20, "bakery", TOMORROW, OfferStatus.ACCEPTED, "david", "david-id", "sam", "sam-id", null, 2);
        given(service.byStatus(OfferStatus.ACCEPTED)).willReturn(List.of(accepted));

        mockMvc.perform(get("/offers").param("status", "ACCEPTED").with(volunteer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].acceptedBy").value("sam"));
    }

    @Test
    void whenGetOneOfferThen200() throws Exception {
        given(service.find(1L)).willReturn(BREAD);

        mockMvc.perform(get("/offers/1").with(shelter()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Bread"));
    }

    @Test
    void whenGetUnknownOfferThen404() throws Exception {
        given(service.find(7L)).willThrow(new OfferNotFoundException(7));

        mockMvc.perform(get("/offers/7").with(shelter()))
                .andExpect(status().isNotFound());
    }

    @Test
    void whenGetMineAsDonorThenOwnOffers() throws Exception {
        given(service.postedBy("david")).willReturn(List.of(BREAD));

        mockMvc.perform(get("/offers/mine").with(donor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].donor").value("david"));
    }

    @Test
    void whenGetMineAsVolunteerThen403() throws Exception {
        mockMvc.perform(get("/offers/mine").with(volunteer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void whenAcceptAsShelterThen200() throws Exception {
        var accepted = new Offer(1L, "Bread", 20, "bakery", TOMORROW, OfferStatus.ACCEPTED, "david", "david-id", "sam", "sam-id", null, 2);
        given(service.accept(1L, "sam", "sam-id")).willReturn(accepted);

        mockMvc.perform(post("/offers/1/accept").with(shelter()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.acceptedBy").value("sam"));
    }

    @Test
    void whenAcceptAsVolunteerThen403() throws Exception {
        mockMvc.perform(post("/offers/1/accept").with(volunteer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void whenAcceptUnauthenticatedThen401() throws Exception {
        mockMvc.perform(post("/offers/1/accept"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void whenAcceptTakenOfferThen409() throws Exception {
        var taken = new Offer(1L, "Bread", 20, "bakery", TOMORROW, OfferStatus.ACCEPTED, "david", "david-id", "hope-house", "hope-house-id", null, 2);
        given(service.accept(1L, "sam", "sam-id")).willThrow(new OfferNotAcceptableException(taken));

        mockMvc.perform(post("/offers/1/accept").with(shelter()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Offer 1 was already accepted"));
    }

    @Test
    void whenShelterNotEligibleThen422() throws Exception {
        given(service.accept(1L, "sam", "sam-id")).willThrow(new ShelterNotEligibleException("sam", "bakery"));

        mockMvc.perform(post("/offers/1/accept").with(shelter()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void whenMatchingIsDownThen503() throws Exception {
        given(service.accept(1L, "sam", "sam-id")).willThrow(new MatchingUnavailableException(new RuntimeException("timeout")));

        mockMvc.perform(post("/offers/1/accept").with(shelter()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
    }

    @Test
    void whenClaimAsVolunteerThen200() throws Exception {
        var claimed = new Offer(1L, "Bread", 20, "bakery", TOMORROW, OfferStatus.CLAIMED, "david", "david-id", "sam", "sam-id", "vera", 3);
        given(service.claim(1L, "vera")).willReturn(claimed);

        mockMvc.perform(post("/offers/1/claim").with(volunteer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLAIMED"))
                .andExpect(jsonPath("$.claimedBy").value("vera"));
    }

    @Test
    void whenClaimAsDonorThen403() throws Exception {
        mockMvc.perform(post("/offers/1/claim").with(donor()))
                .andExpect(status().isForbidden());
    }

    @Test
    void whenClaimUnauthenticatedThen401() throws Exception {
        mockMvc.perform(post("/offers/1/claim"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void whenClaimTakenOfferThen409ProblemDetail() throws Exception {
        var taken = new Offer(1L, "Bread", 20, "bakery", TOMORROW, OfferStatus.CLAIMED, "david", "david-id", "sam", "sam-id", "victor", 3);
        given(service.claim(1L, "vera")).willThrow(new OfferNotClaimableException(taken));

        mockMvc.perform(post("/offers/1/claim").with(volunteer()))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Offer 1 was already claimed"));
    }

    @Test
    void whenClaimBeforeShelterAcceptsThen409() throws Exception {
        given(service.claim(1L, "vera")).willThrow(new OfferNotClaimableException(BREAD));

        mockMvc.perform(post("/offers/1/claim").with(volunteer()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Offer 1 has not been accepted by a shelter yet"));
    }

    @Test
    void whenClaimUnknownOfferThen404ProblemDetail() throws Exception {
        given(service.claim(7L, "vera")).willThrow(new OfferNotFoundException(7));

        mockMvc.perform(post("/offers/7/claim").with(volunteer()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Offer 7 was not found"));
    }

    private static RequestPostProcessor donor() {
        return user("david", "donor");
    }

    private static RequestPostProcessor volunteer() {
        return user("vera", "volunteer");
    }

    private static RequestPostProcessor shelter() {
        return user("sam", "shelter");
    }

    private static RequestPostProcessor user(String name, String role) {
        return jwt()
                .jwt(jwt -> jwt.subject(name + "-id")
                        .claim("preferred_username", name)
                        .claim("roles", List.of(role)))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
