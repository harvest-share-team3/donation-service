package com.example.donationservice.offer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import com.example.donationservice.config.SecurityConfig;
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
    private static final Offer BREAD = new Offer(1L, "Bread", 20, "bakery", TOMORROW, OfferStatus.OPEN, "david", null, 1);

    @Test
    void whenGetOffersAuthenticatedThen200() throws Exception {
        given(service.openOffers()).willReturn(List.of(BREAD));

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
        given(service.post(any(), eq("david"))).willReturn(BREAD);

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
    void whenClaimAsVolunteerThen200() throws Exception {
        var claimed = new Offer(1L, "Bread", 20, "bakery", TOMORROW, OfferStatus.CLAIMED, "david", "vera", 2);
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
        var taken = new Offer(1L, "Bread", 20, "bakery", TOMORROW, OfferStatus.CLAIMED, "david", "victor", 2);
        given(service.claim(1L, "vera")).willThrow(new OfferNotClaimableException(taken));

        mockMvc.perform(post("/offers/1/claim").with(volunteer()))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Offer 1 was already claimed"));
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

    private static RequestPostProcessor user(String name, String role) {
        return jwt()
                .jwt(jwt -> jwt.claim("preferred_username", name).claim("roles", List.of(role)))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
