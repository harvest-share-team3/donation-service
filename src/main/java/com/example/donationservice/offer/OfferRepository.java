package com.example.donationservice.offer;

import java.util.List;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;

public interface OfferRepository extends CrudRepository<Offer, Long> {

    List<Offer> findByStatusOrderByGoodUntil(OfferStatus status);

    List<Offer> findByDonorOrderByGoodUntilDesc(String donor);

    @Modifying
    @Query("""
            UPDATE offer
            SET status = 'ACCEPTED', accepted_by = :shelter, accepted_by_id = :shelterId, version = version + 1
            WHERE id = :id AND status = 'OPEN' AND good_until > now()
            """)
    int accept(long id, String shelter, String shelterId);

    @Modifying
    @Query("""
            UPDATE offer
            SET status = 'CLAIMED', claimed_by = :volunteer, version = version + 1
            WHERE id = :id AND status = 'ACCEPTED' AND good_until > now()
            """)
    int claim(long id, String volunteer);

    @Modifying
    @Query("""
            UPDATE offer
            SET status = 'EXPIRED', version = version + 1
            WHERE status IN ('OPEN', 'ACCEPTED') AND good_until <= now()
            """)
    int expireOverdue();
}
