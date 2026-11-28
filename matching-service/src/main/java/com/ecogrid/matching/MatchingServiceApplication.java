package com.ecogrid.matching;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * EcoGrid Matching Service.
 *
 * Owns the marketplace: energy listings, the buy/sell order-matching
 * (clearing) algorithm, and the resulting trade lifecycle
 * (LISTED -> MATCHING -> MATCHED -> TRANSFER -> SETTLING -> SETTLED). FR-05, FR-06, FR-07.
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableScheduling
public class MatchingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(MatchingServiceApplication.class, args);
    }
}
