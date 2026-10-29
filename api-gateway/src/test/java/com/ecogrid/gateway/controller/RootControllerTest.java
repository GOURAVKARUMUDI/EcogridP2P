package com.ecogrid.gateway.controller;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "ecogrid.jwt.secret=test-only-secret-key-that-is-long-enough-for-hs256-signing"
})
class RootControllerTest {

    @LocalServerPort
    private int port;

    @MockBean
    private DiscoveryClient discoveryClient;

    private WebTestClient client() {
        return WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    @Test
    void getRoot_returnsOkAndMetadata() {
        client().get().uri("/")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.application").isEqualTo("EcoGrid API Gateway")
                .jsonPath("$.status").isEqualTo("UP")
                .jsonPath("$.version").isEqualTo("1.0.0")
                .jsonPath("$.message").isEqualTo("EcoGrid API Gateway is running");
    }

    @Test
    void getActuatorHealth_returnsOkAndStatusUp() {
        client().get().uri("/actuator/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    void getUnknownRoute_returns404() {
        client().get().uri("/this-route-does-not-exist")
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.status").isEqualTo(404)
                .jsonPath("$.error").isEqualTo("NOT_FOUND");
    }
}
