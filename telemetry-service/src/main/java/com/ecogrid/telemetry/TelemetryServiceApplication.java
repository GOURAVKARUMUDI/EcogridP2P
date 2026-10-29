package com.ecogrid.telemetry;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * EcoGrid Telemetry Service.
 *
 * Ingests and serves minute-level smart-meter readings (generation/consumption)
 * per prosumer. High write-volume, append-mostly — isolated from the other
 * bounded contexts so its scaling profile doesn't affect them (FR-04).
 */
@SpringBootApplication
@EnableDiscoveryClient
public class TelemetryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TelemetryServiceApplication.class, args);
    }
}
