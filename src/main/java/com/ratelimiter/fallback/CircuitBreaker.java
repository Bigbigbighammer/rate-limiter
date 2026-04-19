package com.ratelimiter.fallback;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A circuit breaker implementation to prevent cascading failures.
 *
 * <p>The circuit breaker has three states:
 * <ul>
 *   <li>CLOSED: Normal state, all requests are allowed</li>
 *   <li>OPEN: Failing state, all requests are blocked until timeout expires</li>
 *   <li>HALF_OPEN: Recovery state, testing if the service has recovered</li>
 * </ul>
 *
 * <p>Thread-safe implementation using atomic operations.
 */
public class CircuitBreaker {

    private final int failureThreshold;
    private final long resetTimeoutMs;

    private final AtomicInteger failureCount;
    private final AtomicLong lastFailureTime;
    private final AtomicReference<CircuitState> state;

    /**
     * Creates a new circuit breaker with the specified configuration.
     *
     * @param failureThreshold the number of consecutive failures required to open the circuit
     * @param resetTimeoutMs   the time in milliseconds to wait before transitioning from OPEN to HALF_OPEN
     */
    public CircuitBreaker(int failureThreshold, long resetTimeoutMs) {
        if (failureThreshold <= 0) {
            throw new IllegalArgumentException("failureThreshold must be positive");
        }
        if (resetTimeoutMs <= 0) {
            throw new IllegalArgumentException("resetTimeoutMs must be positive");
        }

        this.failureThreshold = failureThreshold;
        this.resetTimeoutMs = resetTimeoutMs;
        this.failureCount = new AtomicInteger(0);
        this.lastFailureTime = new AtomicLong(0);
        this.state = new AtomicReference<>(CircuitState.CLOSED);
    }

    /**
     * Determines if a request should be allowed based on the current circuit state.
     *
     * <p>Behavior by state:
     * <ul>
     *   <li>CLOSED: Always returns true</li>
     *   <li>OPEN: Returns false unless the reset timeout has elapsed, then transitions to HALF_OPEN</li>
     *   <li>HALF_OPEN: Returns true (testing recovery)</li>
     * </ul>
     *
     * @return true if the request should be allowed, false otherwise
     */
    public boolean allowRequest() {
        CircuitState currentState = getState();

        switch (currentState) {
            case CLOSED:
                return true;

            case OPEN:
                // Check if timeout has elapsed
                long lastFailure = lastFailureTime.get();
                long now = System.currentTimeMillis();
                if (now - lastFailure >= resetTimeoutMs) {
                    // Transition to HALF_OPEN
                    if (state.compareAndSet(CircuitState.OPEN, CircuitState.HALF_OPEN)) {
                        return true;
                    }
                    // Another thread beat us to it, check current state
                    return state.get() != CircuitState.OPEN;
                }
                return false;

            case HALF_OPEN:
                return true;

            default:
                return true;
        }
    }

    /**
     * Records a successful request.
     *
     * <p>This resets the failure count and transitions the circuit to CLOSED state
     * if it was in HALF_OPEN state (indicating successful recovery).
     */
    public void recordSuccess() {
        failureCount.set(0);

        // If in HALF_OPEN, transition to CLOSED
        state.compareAndSet(CircuitState.HALF_OPEN, CircuitState.CLOSED);
    }

    /**
     * Records a failed request.
     *
     * <p>This increments the failure count and updates the last failure time.
     * If the failure threshold is reached and the circuit is CLOSED, it transitions to OPEN.
     * If the circuit is HALF_OPEN, it immediately transitions back to OPEN.
     */
    public void recordFailure() {
        lastFailureTime.set(System.currentTimeMillis());

        CircuitState currentState = state.get();

        if (currentState == CircuitState.HALF_OPEN) {
            // Failure in HALF_OPEN immediately reopens the circuit
            state.compareAndSet(CircuitState.HALF_OPEN, CircuitState.OPEN);
            return;
        }

        if (currentState == CircuitState.CLOSED) {
            int newCount = failureCount.incrementAndGet();
            if (newCount >= failureThreshold) {
                // Try to transition to OPEN
                if (state.compareAndSet(CircuitState.CLOSED, CircuitState.OPEN)) {
                    // Successfully transitioned to OPEN
                }
            }
        }
    }

    /**
     * Gets the current state of the circuit breaker.
     *
     * <p>This method checks if the circuit should transition from OPEN to HALF_OPEN
     * based on the elapsed time since the last failure.
     *
     * @return the current circuit state
     */
    public CircuitState getState() {
        CircuitState currentState = state.get();

        if (currentState == CircuitState.OPEN) {
            // Check if we should transition to HALF_OPEN
            long lastFailure = lastFailureTime.get();
            long now = System.currentTimeMillis();
            if (now - lastFailure >= resetTimeoutMs) {
                // Try to transition to HALF_OPEN
                state.compareAndSet(CircuitState.OPEN, CircuitState.HALF_OPEN);
            }
        }

        return state.get();
    }

    /**
     * Resets the circuit breaker to its initial state (CLOSED with no failures).
     */
    public void reset() {
        failureCount.set(0);
        lastFailureTime.set(0);
        state.set(CircuitState.CLOSED);
    }

    /**
     * Gets the current failure count.
     *
     * @return the number of consecutive failures
     */
    public int getFailureCount() {
        return failureCount.get();
    }

    /**
     * Gets the configured failure threshold.
     *
     * @return the failure threshold
     */
    public int getFailureThreshold() {
        return failureThreshold;
    }

    /**
     * Gets the configured reset timeout in milliseconds.
     *
     * @return the reset timeout in milliseconds
     */
    public long getResetTimeoutMs() {
        return resetTimeoutMs;
    }
}
