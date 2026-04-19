package com.ratelimiter.rule;

/**
 * Enum representing the different types of dimensions that can be used for rate limiting.
 */
public enum DimensionType {
    /**
     * Global rate limit applied to all requests.
     */
    GLOBAL,

    /**
     * Rate limit based on API path.
     */
    API,

    /**
     * Rate limit based on user ID.
     */
    USER,

    /**
     * Rate limit based on IP address.
     */
    IP,

    /**
     * Rate limit based on a specific HTTP header value.
     */
    HEADER,

    /**
     * Rate limit based on a specific request parameter value.
     */
    PARAM,

    /**
     * Rate limit based on user group membership.
     */
    USER_GROUP
}
