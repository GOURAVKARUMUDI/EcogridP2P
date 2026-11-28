package com.ecogrid.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configurable per-IP fixed-window rate limits for the API Gateway.
 * Single-instance in-memory limiter (no Redis dependency required for single-host deployment).
 */
@ConfigurationProperties(prefix = "ecogrid.ratelimit")
public class RateLimitProperties {

    private boolean enabled = true;
    private boolean trustProxyHeaders = false;
    private int authRequestsPerMinute = 30;
    private int recommendationRequestsPerMinute = 60;
    private int generalApiRequestsPerMinute = 240;
    private int maxBuckets = 10_000;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isTrustProxyHeaders() {
        return trustProxyHeaders;
    }

    public void setTrustProxyHeaders(boolean trustProxyHeaders) {
        this.trustProxyHeaders = trustProxyHeaders;
    }

    public int getAuthRequestsPerMinute() {
        return authRequestsPerMinute;
    }

    public void setAuthRequestsPerMinute(int authRequestsPerMinute) {
        this.authRequestsPerMinute = authRequestsPerMinute;
    }

    public int getRecommendationRequestsPerMinute() {
        return recommendationRequestsPerMinute;
    }

    public void setRecommendationRequestsPerMinute(int recommendationRequestsPerMinute) {
        this.recommendationRequestsPerMinute = recommendationRequestsPerMinute;
    }

    public int getGeneralApiRequestsPerMinute() {
        return generalApiRequestsPerMinute;
    }

    public void setGeneralApiRequestsPerMinute(int generalApiRequestsPerMinute) {
        this.generalApiRequestsPerMinute = generalApiRequestsPerMinute;
    }

    public int getMaxBuckets() {
        return maxBuckets;
    }

    public void setMaxBuckets(int maxBuckets) {
        this.maxBuckets = maxBuckets;
    }
}
