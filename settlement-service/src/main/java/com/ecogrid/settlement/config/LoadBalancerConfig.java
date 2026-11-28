package com.ecogrid.settlement.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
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

    /**
     * Timeouts keep a slow or hung Matching instance from tying up settlement
     * threads: the call fails fast, becomes HTTP 503 SERVICE_UNAVAILABLE, and the
     * local settlement transaction (including wallet movements) rolls back.
     * Calls are NOT retried automatically, because marking a trade SETTLED is
     * not something to repeat blindly; the client retries the whole settlement,
     * which is safe because a trade can only be settled once.
     */
    @Bean
    @LoadBalanced
    public RestClient.Builder loadBalancedRestClientBuilder(
            @Value("${ecogrid.http.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${ecogrid.http.read-timeout-ms:5000}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        return RestClient.builder().requestFactory(factory);
    }
}
