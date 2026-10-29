package com.ecogrid.prosumer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * EcoGrid Prosumer Service.
 *
 * Owns identity: registration, login, JWT issuance, and prosumer/grid-node
 * profile CRUD. This is the only service that ever sees a raw password.
 */
@SpringBootApplication
@EnableDiscoveryClient
public class ProsumerServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProsumerServiceApplication.class, args);
    }
}
