package com.ecogrid.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * End-to-end verification of Spring Cloud Config Server:
 * - Health endpoint accessible for probes without credentials
 * - Configuration endpoints require HTTP Basic auth (rejects unauthenticated callers with 401)
 * - Serves shared and service-specific properties across default, dev, test, docker, and cloud profiles
 * - Never leaks secrets in config-repo responses
 * - Real Spring Cloud Config Client retrieves centralized properties, honors local overrides,
 *   fails fast when strict mode cannot reach Config Server, and starts gracefully when optional.
 */
@SpringBootTest(classes = ConfigServerApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConfigServerApplicationTests {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("Actuator health endpoint is publicly reachable and UP")
    void actuatorHealth_isUpWithoutAuth() {
        ResponseEntity<String> response = restTemplate.getForEntity("/actuator/health", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("\"status\":\"UP\"");
    }

    @Test
    @DisplayName("Config endpoints reject unauthenticated requests with 401 Unauthorized")
    void configEndpoint_requiresAuthentication() {
        ResponseEntity<String> response = restTemplate.getForEntity("/prosumer-service/default", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("Encrypt endpoint is denied even for authenticated config clients")
    void encryptEndpoint_isDenied() {
        ResponseEntity<String> response = restTemplate
                .withBasicAuth("config-client", "dev-config-secret-change-me")
                .postForEntity("/encrypt", "secret-value", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("Authenticated client retrieves shared + service-specific properties with zero secrets")
    void configEndpoint_servesCentralizedPropertiesWithoutSecrets() {
        ResponseEntity<String> response = restTemplate
                .withBasicAuth("config-client", "dev-config-secret-change-me")
                .getForEntity("/settlement-service/default", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody())
                .contains("ecogrid.config.source")
                .contains("config-server")
                .contains("settlement-and-wallet-ledger")
                .contains("ecogrid.outbox.poll-interval-ms")
                .doesNotContain("JWT_SECRET")
                .doesNotContain("DB_PASSWORD")
                .doesNotContain("INTERNAL_SERVICE_TOKEN");
    }

    @Test
    @DisplayName("Profile-specific configuration resolves docker and cloud profiles accurately")
    void configEndpoint_supportsProfileSelection() {
        ResponseEntity<String> dockerRes = restTemplate
                .withBasicAuth("config-client", "dev-config-secret-change-me")
                .getForEntity("/matching-service/docker", String.class);
        assertThat(dockerRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(dockerRes.getBody())
                .contains("\"ecogrid.environment\":\"docker\"")
                .contains("\"spring.flyway.enabled\":\"true\"");

        ResponseEntity<String> cloudRes = restTemplate
                .withBasicAuth("config-client", "dev-config-secret-change-me")
                .getForEntity("/api-gateway/cloud", String.class);
        assertThat(cloudRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cloudRes.getBody())
                .contains("\"ecogrid.environment\":\"cloud\"")
                .contains("\"ecogrid.security.strict-secret-validation\":\"true\"");
    }

    @Test
    @DisplayName("Real Config Client fetches properties from Config Server and preserves runtime overrides")
    void configClient_retrievesCentralizedConfig_andHonorsOverrides() {
        try (ConfigurableApplicationContext clientCtx = new SpringApplicationBuilder(MinimalClientApp.class)
                .web(WebApplicationType.NONE)
                .profiles("dev")
                .properties(Map.of(
                        "spring.config.name", "isolated-config-client",
                        "spring.application.name", "matching-service",
                        "spring.cloud.config.enabled", "true",
                        "spring.config.import", "configserver:http://localhost:" + port,
                        "spring.cloud.config.username", "config-client",
                        "spring.cloud.config.password", "dev-config-secret-change-me",
                        "spring.cloud.config.fail-fast", "true"
                ))
                // Runtime CLI/env override has higher precedence than centralized Config Server defaults
                .run("--ecogrid.trade.settling-timeout-seconds=120")) {

            var env = clientCtx.getEnvironment();
            // Retrieved from Config Server shared application.properties
            assertThat(env.getProperty("ecogrid.config.source")).isEqualTo("config-server");
            assertThat(env.getProperty("ecogrid.platform.name")).isEqualTo("EcoGrid P2P Energy Trading Platform");
            // Retrieved from Config Server application-dev.properties
            assertThat(env.getProperty("ecogrid.environment")).isEqualTo("dev");
            // Retrieved from Config Server matching-service.properties
            assertThat(env.getProperty("ecogrid.service.role")).isEqualTo("order-matching-engine");
            assertThat(env.getProperty("ecogrid.trade.settling-sweep-ms")).isEqualTo("15000");
            // Local/env override wins over Config Server default (60)
            assertThat(env.getProperty("ecogrid.trade.settling-timeout-seconds")).isEqualTo("120");
        }
    }

    @Test
    @DisplayName("Config Client fails fast when Config Server is unreachable in strict mode")
    void configClient_failsFast_whenUnavailableAndRequired() {
        assertThatThrownBy(() -> new SpringApplicationBuilder(MinimalClientApp.class)
                .web(WebApplicationType.NONE)
                .properties(Map.of(
                        "spring.application.name", "matching-service",
                        "spring.cloud.config.enabled", "true",
                        "spring.config.import", "configserver:http://localhost:1",
                        "spring.cloud.config.fail-fast", "true",
                        "spring.cloud.config.request-connect-timeout", "500",
                        "spring.cloud.config.request-read-timeout", "500"
                ))
                .run())
                .isInstanceOf(Exception.class);
    }

    @Test
    @DisplayName("Config Client starts gracefully when Config Server is unreachable in optional dev/test mode")
    void configClient_startsGracefully_whenOptionalAndUnavailable() {
        try (ConfigurableApplicationContext clientCtx = new SpringApplicationBuilder(MinimalClientApp.class)
                .web(WebApplicationType.NONE)
                .properties(Map.of(
                        "spring.application.name", "matching-service",
                        "spring.cloud.config.enabled", "true",
                        "spring.config.import", "optional:configserver:http://localhost:1",
                        "spring.cloud.config.fail-fast", "false",
                        "spring.cloud.config.request-connect-timeout", "300",
                        "spring.cloud.config.request-read-timeout", "300",
                        "ecogrid.fallback.check", "local-default"
                ))
                .run()) {
            assertThat(clientCtx.getEnvironment().getProperty("ecogrid.fallback.check")).isEqualTo("local-default");
        }
    }

    @Configuration
    @EnableAutoConfiguration
    static class MinimalClientApp {
    }
}
