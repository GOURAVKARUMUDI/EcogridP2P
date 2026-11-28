package com.ecogrid.matching.exception;

/**
 * Thrown when a buyer attempts to execute a previously generated recommendation
 * whose underlying listings have changed (drained, cancelled, expired, or repriced higher)
 * or whose total cost now exceeds the buyer's budget cap.
 */
public class StaleRecommendationException extends RuntimeException {
    public StaleRecommendationException(String message) {
        super(message);
    }
}
