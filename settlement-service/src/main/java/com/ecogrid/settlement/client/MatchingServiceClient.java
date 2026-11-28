package com.ecogrid.settlement.client;

import com.ecogrid.settlement.exception.MatchingServiceUnavailableException;
import com.ecogrid.settlement.exception.TradeNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * Calls Matching Service's REST API by logical service name
 * ({@code http://MATCHING-SERVICE/...}), resolved to a live instance by
 * Spring Cloud LoadBalancer + Eureka. This is genuine service-to-service
 * communication through discovery — not a hardcoded host/port.
 *
 * Every request also carries {@code X-Internal-Token}, a shared secret that
 * lets Matching Service's AccessGuard trust this call even though it carries
 * no end-user {@code X-Auth-*} headers (those only exist on requests that
 * passed through the Gateway) — see matching-service's AccessGuard.
 */
import java.util.UUID;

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
        try {
            return restClient.get()
                    .uri("/api/matching/trades/{id}", tradeId)
                    .retrieve()
                    .body(TradeDetails.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new TradeNotFoundException(tradeId);
        } catch (ResourceAccessException e) {
            throw new MatchingServiceUnavailableException(e);
        }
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
            restClient.patch()
                    .uri("/api/matching/trades/{id}/status", tradeId)
                    .body(Map.of("tradeStatus", targetStatus))
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound e) {
            throw new TradeNotFoundException(tradeId);
        } catch (ResourceAccessException e) {
            throw new MatchingServiceUnavailableException(e);
        }
    }
}
