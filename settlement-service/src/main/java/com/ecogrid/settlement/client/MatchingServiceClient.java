package com.ecogrid.settlement.client;

import com.ecogrid.settlement.config.CorrelationIdServletFilter;
import com.ecogrid.settlement.exception.MatchingServiceUnavailableException;
import com.ecogrid.settlement.exception.SettlementConflictException;
import com.ecogrid.settlement.exception.TradeNotFoundException;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.UUID;

/**
 * Calls Matching Service's REST API by logical service name
 * ({@code http://MATCHING-SERVICE/...}), resolved to a live instance by
 * Spring Cloud LoadBalancer + Eureka.
 *
 * Every request carries {@code X-Internal-Token} for service-to-service
 * authentication and propagates {@code X-Correlation-Id} from SLF4J MDC.
 * Only read-only idempotent {@link #getTrade(UUID)} retries once on transient
 * connectivity/5xx failures; non-idempotent state mutations never blindly retry.
 */
@Component
public class MatchingServiceClient {

    private static final String BASE_URL = "http://MATCHING-SERVICE";

    private final RestClient restClient;

    public MatchingServiceClient(RestClient.Builder loadBalancedRestClientBuilder,
                                  @Value("${ecogrid.internal.token}") String internalToken) {
        this.restClient = loadBalancedRestClientBuilder
                .baseUrl(BASE_URL)
                .defaultHeader("X-Internal-Token", internalToken)
                .build();
    }

    public TradeDetails getTrade(UUID tradeId) {
        RuntimeException lastTransient = null;
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                var spec = restClient.get().uri("/api/matching/trades/{id}", tradeId);
                attachCorrelationId(spec);
                return spec.retrieve().body(TradeDetails.class);
            } catch (HttpClientErrorException.NotFound e) {
                throw new TradeNotFoundException(tradeId);
            } catch (ResourceAccessException | HttpServerErrorException e) {
                lastTransient = e;
                if (attempt == 1) {
                    try {
                        Thread.sleep(150L);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new MatchingServiceUnavailableException(e);
                    }
                }
            }
        }
        throw new MatchingServiceUnavailableException(lastTransient);
    }

    public void markTradeSettling(UUID tradeId) {
        updateTradeStatus(tradeId, "SETTLING");
    }

    public void revertTradeSettling(UUID tradeId, String previousStatus) {
        String target = "TRANSFER".equalsIgnoreCase(previousStatus) ? "TRANSFER" : "MATCHED";
        updateTradeStatus(tradeId, target);
    }

    public void markTradeSettled(UUID tradeId) {
        updateTradeStatus(tradeId, "SETTLED");
    }

    private void updateTradeStatus(UUID tradeId, String targetStatus) {
        try {
            var spec = restClient.patch()
                    .uri("/api/matching/trades/{id}/status", tradeId)
                    .body(Map.of("tradeStatus", targetStatus));
            attachCorrelationId(spec);
            spec.retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.NotFound e) {
            throw new TradeNotFoundException(tradeId);
        } catch (HttpClientErrorException.Conflict e) {
            throw new SettlementConflictException(
                    "Trade " + tradeId + " cannot transition to " + targetStatus + ": " + e.getStatusText());
        } catch (ResourceAccessException | HttpServerErrorException e) {
            throw new MatchingServiceUnavailableException(e);
        }
    }

    private void attachCorrelationId(RestClient.RequestHeadersSpec<?> spec) {
        String cid = MDC.get(CorrelationIdServletFilter.HEADER);
        if (StringUtils.hasText(cid)) {
            spec.header(CorrelationIdServletFilter.HEADER, cid);
        }
    }
}
