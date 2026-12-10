package com.example.donationservice.offer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.example.donationservice.matching.MatchingClient;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@SpringBootTest
@Testcontainers
class OfferPublishingTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbitmq = new RabbitMQContainer("rabbitmq:4-management");

    @MockitoBean
    JwtDecoder jwtDecoder;

    @MockitoBean
    MatchingClient matching;

    @Autowired
    OfferService service;

    @Autowired
    OfferRepository repository;

    @Autowired
    AmqpAdmin admin;

    @Autowired
    RabbitTemplate rabbit;

    @Autowired
    ObjectMapper json;

    @BeforeEach
    void listen() {
        listenTo("offer-posted");
        listenTo("delivery-requested");
        listenTo("offer-claimed");
    }

    @Test
    void whenDonorPostsThenOfferIsSavedAndOfferPostedIsQueued() throws Exception {
        var request = new NewOffer("Bagels", 30, "bakery", Instant.now().plus(1, ChronoUnit.DAYS));

        var offer = service.post(request, "david", "david-id");

        assertThat(repository.findById(offer.id())).get()
                .extracting(Offer::status)
                .isEqualTo(OfferStatus.OPEN);

        var event = next("offer-posted");
        assertThat(event)
                .containsOnlyKeys("eventId", "offerId", "title", "quantity", "category", "goodUntil", "donor")
                .containsEntry("offerId", offer.id().intValue())
                .containsEntry("title", "Bagels")
                .containsEntry("quantity", 30)
                .containsEntry("category", "bakery")
                .containsEntry("donor", "david")
                .containsKey("eventId")
                .containsKey("goodUntil");
    }

    @Test
    void whenSaveFailsThenNothingIsQueued() {
        var request = new NewOffer("Milk", 0, "dairy", Instant.now().plus(1, ChronoUnit.DAYS));

        assertThatThrownBy(() -> service.post(request, "david", "david-id"))
                .isInstanceOf(RuntimeException.class);

        assertThat(rabbit.receive(queueFor("offer-posted"), 1000)).isNull();
    }

    @Test
    void whenShelterAcceptsThenDeliveryRequestedIsQueued() throws Exception {
        given(matching.isEligible("sam", "prepared")).willReturn(true);
        var offer = service.post(new NewOffer("Soup", 12, "prepared",
                Instant.now().plus(1, ChronoUnit.DAYS)), "david", "david-id");
        next("offer-posted");

        service.accept(offer.id(), "sam", "sam-id");

        var event = next("delivery-requested");
        assertThat(event)
                .containsOnlyKeys("eventId", "offerId", "restaurantId", "shelterId",
                        "title", "quantity", "category", "createdAt")
                .containsEntry("offerId", offer.id().intValue())
                .containsEntry("restaurantId", "david-id")
                .containsEntry("shelterId", "sam-id")
                .containsEntry("title", "Soup")
                .containsEntry("quantity", 12)
                .containsEntry("category", "prepared");
        assertThat(Instant.parse((String) event.get("createdAt"))).isBefore(Instant.now().plusSeconds(1));
    }

    @Test
    void whenVolunteerClaimsThenOfferClaimedIsQueued() throws Exception {
        given(matching.isEligible("sam", "produce")).willReturn(true);
        var offer = service.post(new NewOffer("Apples", 40, "produce",
                Instant.now().plus(1, ChronoUnit.DAYS)), "david", "david-id");
        service.accept(offer.id(), "sam", "sam-id");

        service.claim(offer.id(), "vera");

        var event = next("offer-claimed");
        assertThat(event)
                .containsOnlyKeys("eventId", "offerId", "volunteer", "goodUntil", "shelter")
                .containsEntry("offerId", offer.id().intValue())
                .containsEntry("volunteer", "vera")
                .containsEntry("shelter", "sam");
    }

    private final Map<String, String> queues = new HashMap<>();

    private void listenTo(String destination) {
        var exchange = new TopicExchange(destination);
        var queue = new Queue(destination + ".test." + UUID.randomUUID(), false, true, true);
        admin.declareExchange(exchange);
        admin.declareQueue(queue);
        admin.declareBinding(BindingBuilder.bind(queue).to(exchange).with("#"));
        queues.put(destination, queue.getName());
    }

    private Map<String, Object> next(String destination) throws Exception {
        Message message = rabbit.receive(queueFor(destination), 5000);
        assertThat(message).as("message on " + destination).isNotNull();
        return json.readValue(message.getBody(), new TypeReference<>() {
        });
    }

    private String queueFor(String destination) {
        return queues.get(destination);
    }
}
