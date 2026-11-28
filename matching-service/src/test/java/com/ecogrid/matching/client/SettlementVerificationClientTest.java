package com.ecogrid.matching.client;

import com.ecogrid.matching.config.CorrelationIdServletFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SettlementVerificationClientTest {

    private static final UUID TRADE_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private MockRestServiceServer server;
    private SettlementVerificationClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new SettlementVerificationClient(builder, "internal-secret");
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void checkSettlementExists_mapsCommittedNotFoundAndUnavailable() {
        MDC.put(CorrelationIdServletFilter.HEADER, "cid-verify");
        server.expect(requestTo("http://SETTLEMENT-SERVICE/api/settlement/internal/trade/" + TRADE_ID + "/status"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Internal-Token", "internal-secret"))
                .andExpect(header(CorrelationIdServletFilter.HEADER, "cid-verify"))
                .andRespond(withSuccess());
        assertThat(client.checkSettlementExists(TRADE_ID))
                .isEqualTo(SettlementVerificationClient.LookupStatus.COMMITTED);
        server.verify();

        server.reset();
        MDC.clear();
        server.expect(requestTo("http://SETTLEMENT-SERVICE/api/settlement/internal/trade/" + TRADE_ID + "/status"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertThat(client.checkSettlementExists(TRADE_ID))
                .isEqualTo(SettlementVerificationClient.LookupStatus.NOT_FOUND);
        server.verify();

        server.reset();
        server.expect(requestTo("http://SETTLEMENT-SERVICE/api/settlement/internal/trade/" + TRADE_ID + "/status"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThat(client.checkSettlementExists(TRADE_ID))
                .isEqualTo(SettlementVerificationClient.LookupStatus.UNAVAILABLE);

        server.verify();
    }
}
