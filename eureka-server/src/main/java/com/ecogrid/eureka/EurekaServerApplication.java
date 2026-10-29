package com.ecogrid.eureka;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

/**
 * EcoGrid Service Discovery Server.
 *
 * Every business microservice (Prosumer, Telemetry, Matching, Settlement)
 * and the API Gateway register themselves here on startup and heartbeat
 * every 30s. The Gateway resolves logical service names (e.g.
 * {@code lb://MATCHING-SERVICE}) against this registry instead of using
 * hardcoded host:port addresses, which is what makes horizontal scaling
 * and load balancing possible with zero Gateway reconfiguration.
 */
@SpringBootApplication
@EnableEurekaServer
public class EurekaServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(EurekaServerApplication.class, args);
    }
}
