package com.ecogrid.settlement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * EcoGrid Settlement Service.
 *
 * Owns the ledger: settles a MATCHED trade, computes a SHA-256 transaction
 * hash over its immutable fields (a cryptographically verifiable
 * micro-ledger — explicitly NOT a blockchain, see docs/security.md §8), and
 * calls back into Matching Service — via Eureka service discovery and
 * client-side load balancing, not a hardcoded address — to close the trade's
 * lifecycle. FR-08.
 */
@SpringBootApplication
@EnableDiscoveryClient
public class SettlementServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(SettlementServiceApplication.class, args);
    }
}
