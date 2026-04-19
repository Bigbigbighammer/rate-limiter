package com.ratelimiter.fallback;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for CircuitBreaker.
 */
class CircuitBreakerTest {

    private CircuitBreaker circuitBreaker;

    @BeforeEach
    void setUp() {
        circuitBreaker = new CircuitBreaker(3, 1000); // 3 failures, 1 second timeout
    }

    @Test
    void testInitialState() {
        assertEquals(CircuitState.CLOSED, circuitBreaker.getState());
        assertTrue(circuitBreaker.allowRequest());
        assertEquals(0, circuitBreaker.getFailureCount());
    }

    @Test
    void testOpenAfterFailureThreshold() {
        // Record failures below threshold
        circuitBreaker.recordFailure();
        assertEquals(CircuitState.CLOSED, circuitBreaker.getState());
        assertEquals(1, circuitBreaker.getFailureCount());
        assertTrue(circuitBreaker.allowRequest());

        circuitBreaker.recordFailure();
        assertEquals(CircuitState.CLOSED, circuitBreaker.getState());
        assertEquals(2, circuitBreaker.getFailureCount());
        assertTrue(circuitBreaker.allowRequest());

        // Record third failure to reach threshold
        circuitBreaker.recordFailure();
        assertEquals(CircuitState.OPEN, circuitBreaker.getState());
        assertFalse(circuitBreaker.allowRequest());
    }

    @Test
    void testHalfOpenAfterTimeout() throws InterruptedException {
        // Create circuit breaker with short timeout
        circuitBreaker = new CircuitBreaker(2, 100); // 2 failures, 100ms timeout

        // Open the circuit
        circuitBreaker.recordFailure();
        circuitBreaker.recordFailure();
        assertEquals(CircuitState.OPEN, circuitBreaker.getState());
        assertFalse(circuitBreaker.allowRequest());

        // Wait for timeout
        Thread.sleep(150);

        // Check state - should be HALF_OPEN now
        assertEquals(CircuitState.HALF_OPEN, circuitBreaker.getState());
        assertTrue(circuitBreaker.allowRequest());
    }

    @Test
    void testCloseAfterSuccessInHalfOpen() throws InterruptedException {
        // Create circuit breaker with short timeout
        circuitBreaker = new CircuitBreaker(2, 100);

        // Open the circuit
        circuitBreaker.recordFailure();
        circuitBreaker.recordFailure();
        assertEquals(CircuitState.OPEN, circuitBreaker.getState());

        // Wait for timeout to enter HALF_OPEN
        Thread.sleep(150);
        assertEquals(CircuitState.HALF_OPEN, circuitBreaker.getState());

        // Record success - should close the circuit
        circuitBreaker.recordSuccess();
        assertEquals(CircuitState.CLOSED, circuitBreaker.getState());
        assertEquals(0, circuitBreaker.getFailureCount());
        assertTrue(circuitBreaker.allowRequest());
    }

    @Test
    void testOpenAfterFailureInHalfOpen() throws InterruptedException {
        // Create circuit breaker with short timeout
        circuitBreaker = new CircuitBreaker(2, 100);

        // Open the circuit
        circuitBreaker.recordFailure();
        circuitBreaker.recordFailure();
        assertEquals(CircuitState.OPEN, circuitBreaker.getState());

        // Wait for timeout to enter HALF_OPEN
        Thread.sleep(150);
        assertEquals(CircuitState.HALF_OPEN, circuitBreaker.getState());

        // Record failure in HALF_OPEN - should reopen the circuit
        circuitBreaker.recordFailure();
        assertEquals(CircuitState.OPEN, circuitBreaker.getState());
        assertFalse(circuitBreaker.allowRequest());
    }

    @Test
    void testSuccessResetsFailureCount() {
        // Record some failures
        circuitBreaker.recordFailure();
        circuitBreaker.recordFailure();
        assertEquals(2, circuitBreaker.getFailureCount());

        // Record success - should reset failure count
        circuitBreaker.recordSuccess();
        assertEquals(0, circuitBreaker.getFailureCount());
        assertEquals(CircuitState.CLOSED, circuitBreaker.getState());
    }

    @Test
    void testReset() {
        // Open the circuit
        circuitBreaker.recordFailure();
        circuitBreaker.recordFailure();
        circuitBreaker.recordFailure();
        assertEquals(CircuitState.OPEN, circuitBreaker.getState());

        // Reset
        circuitBreaker.reset();
        assertEquals(CircuitState.CLOSED, circuitBreaker.getState());
        assertEquals(0, circuitBreaker.getFailureCount());
        assertTrue(circuitBreaker.allowRequest());
    }

    @Test
    void testInvalidConstructorArguments() {
        assertThrows(IllegalArgumentException.class, () -> new CircuitBreaker(0, 1000));
        assertThrows(IllegalArgumentException.class, () -> new CircuitBreaker(-1, 1000));
        assertThrows(IllegalArgumentException.class, () -> new CircuitBreaker(3, 0));
        assertThrows(IllegalArgumentException.class, () -> new CircuitBreaker(3, -100));
    }

    @Test
    void testFailureCountDoesNotIncreaseInOpenState() {
        // Open the circuit
        circuitBreaker.recordFailure();
        circuitBreaker.recordFailure();
        circuitBreaker.recordFailure();
        assertEquals(CircuitState.OPEN, circuitBreaker.getState());
        assertEquals(3, circuitBreaker.getFailureCount());

        // Record another failure - count should not increase (we're already OPEN)
        circuitBreaker.recordFailure();
        assertEquals(3, circuitBreaker.getFailureCount());
    }

    @Test
    void testAllowRequestTransitionsToHalfOpen() throws InterruptedException {
        // Create circuit breaker with short timeout
        circuitBreaker = new CircuitBreaker(2, 100);

        // Open the circuit
        circuitBreaker.recordFailure();
        circuitBreaker.recordFailure();
        assertEquals(CircuitState.OPEN, circuitBreaker.getState());
        assertFalse(circuitBreaker.allowRequest());

        // Wait for timeout
        Thread.sleep(150);

        // allowRequest should return true and transition to HALF_OPEN
        assertTrue(circuitBreaker.allowRequest());
        assertEquals(CircuitState.HALF_OPEN, circuitBreaker.getState());
    }
}
