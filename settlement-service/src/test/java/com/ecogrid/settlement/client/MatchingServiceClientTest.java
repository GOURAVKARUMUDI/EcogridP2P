package com.ecogrid.settlement.client;

import com.ecogrid.settlement.config.CorrelationIdServletFilter;
import com.ecogrid.settlement.exception.MatchingServiceUnavailableException;
import com.ecogrid.settlement.exception.SettlementConflictException;
import com.ecogrid.settlement.exception.TradeNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class MatchingServiceClientTest {

    private static final UUID TRADE_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private MockRestServiceServer server;
    private MatchingServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new MatchingServiceClient(builder, "internal-secret");
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void getTrade_succeedsAndPropagatesCorrelationId() {
        MDC.put(CorrelationIdServletFilter.HEADER, "cid-abc");
        server.expect(requestTo("http://MATCHING-SERVICE/api/matching/trades/" + TRADE_ID))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Internal-Token", "internal-secret"))
                .andExpect(header(CorrelationIdServletFilter.HEADER, "cid-abc"))
                .andRespond(withSuccess("""
                        {"tradeId":"%s","listingId":"22222222-2222-4222-8222-222222222222",
                         "sellerId":"33333333-3333-4333-8333-333333333333",
                         "buyerId":"44444444-4444-4444-8444-444444444444",
                         "energyAmount":5.0,"clearingPrice":4.0,"tradeStatus":"TRANSFER"}
                        """.formatted(TRADE_ID), MediaType.APPLICATION_JSON));

        TradeDetails trade = client.getTrade(TRADE_ID);
        assertThat(trade.tradeId()).isEqualTo(TRADE_ID);
        assertThat(trade.tradeStatus()).isEqualTo("TRANSFER");
        server.verify();
    }

    @Test
    void getTrade_retriesOnceOn5xxAndSucceeds() {
        server.expect(requestTo("http://MATCHING-SERVICE/api/matching/trades/" + TRADE_ID))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo("http://MATCHING-SERVICE/api/matching/trades/" + TRADE_ID))
                .andRespond(withSuccess("""
                        {"tradeId":"%s","listingId":"22222222-2222-4222-8222-222222222222",
                         "sellerId":"33333333-3333-4333-8333-333333333333",
                         "buyerId":"44444444-4444-4444-8444-444444444444",
                         "energyAmount":5.0,"clearingPrice":4.0,"tradeStatus":"MATCHED"}
                        """.formatted(TRADE_ID), MediaType.APPLICATION_JSON));

        TradeDetails trade = client.getTrade(TRADE_ID);
        assertThat(trade.tradeStatus()).isEqualTo("MATCHED");
        server.verify();
    }

    @Test
    void getTrade_throwsNotFoundOn404AndUnavailableAfterTwo5xx() {
        server.expect(requestTo("http://MATCHING-SERVICE/api/matching/trades/" + TRADE_ID))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> client.getTrade(TRADE_ID))
                .isInstanceOf(TradeNotFoundException.class);
        server.verify();

        server.reset();
        server.expect(requestTo("http://MATCHING-SERVICE/api/matching/trades/" + TRADE_ID))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo("http://MATCHING-SERVICE/api/matching/trades/" + TRADE_ID))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThatThrownBy(() -> client.getTrade(TRADE_ID))
                .isInstanceOf(MatchingServiceUnavailableException.class);
        server.verify();
    }

    @Test
    void patchStatusMethods_handleSuccess404409And503() {
        server.expect(requestTo("http://MATCHING-SERVICE/api/matching/trades/" + TRADE_ID + "/status"))
                .andExpect(method(HttpMethod.PATCH))
                .andRespond(withSuccess());
        client.markTradeSettling(TRADE_ID);
        server.verify();

        server.reset();
        server.expect(requestTo("http://MATCHING-SERVICE/api/matching/trades/" + TRADE_ID + "/status"))
                .andExpect(method(HttpMethod.PATCH))
                .andRespond(withSuccess());
        client.revertTradeSettling(TRADE_ID, "TRANSFER");
        server.verify();

        server.reset();
        server.expect(requestTo("http://MATCHING-SERVICE/api/matching/trades/" + TRADE_ID + "/status"))
                .andExpect(method(HttpMethod.PATCH))
                .andRespond(withSuccess());
        client.revertTradeSettling(TRADE_ID, "MATCHED");
        server.verify();

        server.reset();
        server.expect(requestTo("http://MATCHING-SERVICE/api/matching/trades/" + TRADE_ID + "/status"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> client.markTradeSettled(TRADE_ID))
                .isInstanceOf(TradeNotFoundException.class);
        server.verify();

        server.reset();
        server.expect(requestTo("http://MATCHING-SERVICE/api/matching/trades/" + TRADE_ID + "/status"))
                .andRespond(withStatus(HttpStatus.CONFLICT));
        assertThatThrownBy(() -> client.markTradeSettled(TRADE_ID))
                .isInstanceOf(SettlementConflictException.class);
        server.verify();

        server.reset();
        server.expect(requestTo("http://MATCHING-SERVICE/api/matching/trades/" + TRADE_ID + "/status"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        assertThatThrownBy(() -> client.markTradeSettled(TRADE_ID))
                .isInstanceOf(MatchingServiceUnavailableException.class);
        server.verify();
    }
}
