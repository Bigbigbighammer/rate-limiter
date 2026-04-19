package com.ratelimiter.response;

import com.ratelimiter.model.RateLimitResult;

/**
 * Interface for formatting rate limit results into responses.
 * Allows custom response formats for different integration scenarios.
 */
public interface RateLimitResponseFormatter {

    /**
     * Formats a rate limit result into a string response.
     *
     * @param result     the rate limit result
     * @param includeKey whether to include the rate limit key in the response
     * @return the formatted response string
     */
    String format(RateLimitResult result, boolean includeKey);

    /**
     * Gets the content type for this formatter's output.
     *
     * @return the MIME content type
     */
    String getContentType();
}
