package com.ratelimiter.rule;

/**
 * Enum representing the different rate limiting algorithms supported.
 */
public enum Algorithm {
    /**
     * Token bucket algorithm - allows burst traffic up to bucket capacity.
     */
    TOKEN_BUCKET,

    /**
     * Sliding window algorithm - provides smooth rate limiting over a time window.
     */
    SLIDING_WINDOW,

    /**
     * Fixed window algorithm - counts requests in fixed time intervals.
     */
    FIXED_WINDOW,

    /**
     * Leaky bucket algorithm - smooths out burst traffic at a constant rate.
     */
    LEAKY_BUCKET
}
