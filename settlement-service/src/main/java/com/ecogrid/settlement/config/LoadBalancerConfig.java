package com.ecogrid.settlement.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * A {@code @LoadBalanced} {@link RestClient.Builder} resolves {@code http://SERVICE-NAME}
 * URIs against Eureka via Spring Cloud LoadBalancer, exactly like the Gateway's
 * {@code lb://} routes — this is how Settlement Service calls Matching Service
 * without ever knowing a concrete host:port (FR-12, demonstrated at the
 * service-to-service level, not just Gateway-to-service).
 */
@Configuration
public class LoadBalancerConfig {

    @Bean
    @LoadBalanced
    public RestClient.Builder loadBalancedRestClientBuilder() {
        return RestClient.builder();
    }
}
