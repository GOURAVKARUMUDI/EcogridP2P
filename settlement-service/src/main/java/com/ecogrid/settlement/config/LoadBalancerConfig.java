package com.ecogrid.settlement.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * A {@code @LoadBalanced} {@link RestClient.Builder} resolves {@code http://SERVICE-NAME}
 * URIs against Eureka via Spring Cloud LoadBalancer, exactly like the Gateway's
 * {@code lb://} routes — this is how Settlement Service calls Matching Service
 * without ever knowing a concrete host:port (FR-12, demonstrated at the
 * service-to-service level, not just Gateway-to-service).
 *
 * Uses {@link JdkClientHttpRequestFactory} backed by {@link java.net.http.HttpClient}
 * so HTTP {@code PATCH} requests are natively supported (unlike JDK
 * {@code HttpURLConnection} / {@code SimpleClientHttpRequestFactory}).
 */
@Configuration
public class LoadBalancerConfig {

    @Bean
    @LoadBalanced
    public RestClient.Builder loadBalancedRestClientBuilder(
            @Value("${ecogrid.http.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${ecogrid.http.read-timeout-ms:5000}") int readTimeoutMs) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        return RestClient.builder().requestFactory(factory);
    }
}
