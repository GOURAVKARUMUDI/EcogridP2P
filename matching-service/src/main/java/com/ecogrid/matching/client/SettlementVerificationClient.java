package com.ecogrid.matching.client;

import com.ecogrid.matching.config.CorrelationIdServletFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.UUID;

/**
 * Consults Settlement Service over Eureka ({@code http://SETTLEMENT-SERVICE})
 * with {@code X-Internal-Token} before releasing a stale {@code SETTLING} lease.
 *
 * Guarantees that crash-recovery can NEVER reopen a trade whose financial
 * settlement was already committed in Settlement Service (preventing split-brain
 * cancellation or double-settlement).
 */
@Component
public class SettlementVerificationClient {

    private static final Logger log = LoggerFactory.getLogger(SettlementVerificationClient.class);
    private static final String BASE_URL = "http://SETTLEMENT-SERVICE";

    public enum LookupStatus {
        COMMITTED,
        NOT_FOUND,
        UNAVAILABLE
    }

    private final RestClient restClient;

    public SettlementVerificationClient(
            RestClient.Builder loadBalancedRestClientBuilder,
            @Value("${ecogrid.internal.token}") String internalToken) {
        this.restClient = loadBalancedRestClientBuilder
                .baseUrl(BASE_URL)
                .defaultHeader("X-Internal-Token", internalToken)
                .build();
    }

    public LookupStatus checkSettlementExists(UUID tradeId) {
        try {
            var spec = restClient.get().uri("/api/settlement/internal/trade/{tradeId}/status", tradeId);
            String cid = MDC.get(CorrelationIdServletFilter.HEADER);
            if (StringUtils.hasText(cid)) {
                spec.header(CorrelationIdServletFilter.HEADER, cid);
            }
            spec.retrieve().toBodilessEntity();
            return LookupStatus.COMMITTED;
        } catch (HttpClientErrorException.NotFound e) {
            return LookupStatus.NOT_FOUND;
        } catch (Exception e) {
            log.warn("Unable to verify settlement status for tradeId={} (holding SETTLING lease safely): {}",
                    tradeId, e.getMessage());
            return LookupStatus.UNAVAILABLE;
        }
    }
}
