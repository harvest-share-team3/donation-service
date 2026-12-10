package com.example.donationservice.matching;

import java.net.URI;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("harvestshare.matching")
public record MatchingProperties(URI url, Duration connectTimeout, Duration readTimeout) {
}
