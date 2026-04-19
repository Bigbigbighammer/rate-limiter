package com.ratelimiter.fallback;

/**
 * Represents the state of a circuit breaker.
 */
public enum CircuitState {
    /**
     * Normal state, requests pass through.
     * The circuit is healthy and all requests are allowed.
     */
    CLOSED,

    /**
     * Failing state, requests are blocked.
     * The circuit has detected too many failures and is protecting the system.
     */
    OPEN,

    /**
     * Recovery state, testing if service recovered.
     * The circuit allows a limited number of requests to test if the service has recovered.
     */
    HALF_OPEN
}
