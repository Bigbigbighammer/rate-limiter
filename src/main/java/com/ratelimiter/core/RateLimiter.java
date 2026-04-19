package com.ratelimiter.core;

import com.ratelimiter.model.RateLimitRequest;
import com.ratelimiter.model.RateLimitResponse;
import com.ratelimiter.model.RateLimitResult;

import java.util.List;

/**
 * Core interface for rate limiting operations.
 * Provides methods to check rate limits and get formatted responses.
 */
public interface RateLimiter {

    /**
     * Checks if a request is allowed under the configured rate limit rules.
     *
     * @param request the rate limit request
     * @return the result of the rate limit check
     */
    RateLimitResult check(RateLimitRequest request);

    /**
     * Checks rate limit and returns a formatted response.
     *
     * @param request the rate limit request
     * @return the formatted rate limit response
     */
    RateLimitResponse checkAndFormat(RateLimitRequest request);

    /**
     * Checks rate limit against a specific rule.
     *
     * @param request the rate limit request
     * @param ruleId  the specific rule ID to check against
     * @return the result of the rate limit check
     */
    RateLimitResult check(RateLimitRequest request, String ruleId);

    /**
     * Checks rate limit against multiple requests in batch.
     *
     * @param requests the list of rate limit requests
     * @return the list of results in the same order
     */
    List<RateLimitResult> checkBatch(List<RateLimitRequest> requests);
}
