package com.ecogrid.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * EcoGrid API Gateway.
 *
 * Single entry point for every client request. Responsibilities:
 *  - Resolve logical service names to live instances via Eureka ({@code lb://SERVICE-NAME})
 *  - Validate JWTs on every protected route before forwarding
 *  - Apply centralized CORS policy
 *  - Stamp/propagate a correlation ID for cross-service tracing
 *  - Translate downstream failures into a consistent error contract
 */
@SpringBootApplication
@EnableDiscoveryClient
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
