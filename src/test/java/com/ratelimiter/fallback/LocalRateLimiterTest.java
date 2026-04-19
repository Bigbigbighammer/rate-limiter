package com.ratelimiter.fallback;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for LocalRateLimiter.
 */
class LocalRateLimiterTest {

    @BeforeEach
    void setUp() {
        LocalRateLimiter.clearAll();
    }

    @Test
    void testTryAcquire_underLimit() throws InterruptedException {
        // Create a rate limiter with high rate: 100 permits per second
        // (refillRate = 100000 means 100 permits per second = 100000 / 1000)
        LocalRateLimiter limiter = LocalRateLimiter.createForRule(10, 100000);

        // Wait for permits to accumulate (at 100 permits/sec, 100ms gives ~10 permits)
        Thread.sleep(100);

        // Should be able to acquire permits under the limit
        for (int i = 0; i < 5; i++) {
            assertTrue(limiter.tryAcquire(),
                "Should allow request " + (i + 1) + " of 5 under limit");
        }
    }

    @Test
    void testTryAcquire_overLimit() {
        // Create a rate limiter with low rate: 1 permit per second
        // refillRate = 1000 means 1 permit per second
        LocalRateLimiter limiter = LocalRateLimiter.createForRule(10, 1000);

        // Acquire permits rapidly - should eventually be denied
        int allowed = 0;
        int denied = 0;

        // Try to acquire 20 permits rapidly
        for (int i = 0; i < 20; i++) {
            if (limiter.tryAcquire()) {
                allowed++;
            } else {
                denied++;
            }
        }

        // Guava RateLimiter starts with some permits available (smooth bursting)
        // but with such a low rate, we should definitely see some denials
        assertTrue(denied > 0,
            "Should deny some requests over limit. Allowed: " + allowed + ", Denied: " + denied);
    }

    @Test
    void testTryAcquire_withRefill() throws InterruptedException {
        // Create a rate limiter with 10 capacity and 100 permits per second
        // refillRate = 100000 means 100 permits per second
        LocalRateLimiter limiter = LocalRateLimiter.createForRule(10, 100000);

        // Exhaust the initial permits
        int initialAllowed = 0;
        for (int i = 0; i < 20; i++) {
            if (limiter.tryAcquire()) {
                initialAllowed++;
            }
        }

        // Wait for some refill (at 100 permits/sec, waiting 50ms should give ~5 permits)
        Thread.sleep(50);

        // Should be able to acquire again after refill
        int afterRefillAllowed = 0;
        for (int i = 0; i < 5; i++) {
            if (limiter.tryAcquire()) {
                afterRefillAllowed++;
            }
        }

        assertTrue(afterRefillAllowed > 0,
            "Should allow requests again after refill. Initial allowed: " + initialAllowed
                + ", After refill allowed: " + afterRefillAllowed);
    }

    @Test
    void testCreateForRule() {
        int capacity = 10;
        int refillRate = 1000; // 1 permit per second

        LocalRateLimiter limiter = LocalRateLimiter.createForRule(capacity, refillRate);

        assertNotNull(limiter, "Factory method should create non-null limiter");
        assertEquals(capacity, limiter.getCapacity(),
            "Capacity should match the specified value");
    }

    @Test
    void testGetOrCreate_newLimiter() {
        String ruleId = "test-rule";
        int capacity = 5;
        int refillRate = 5000; // 5 permits per second

        LocalRateLimiter limiter = LocalRateLimiter.getOrCreate(ruleId, capacity, refillRate);

        assertNotNull(limiter, "Should create new limiter");
        assertEquals(capacity, limiter.getCapacity(),
            "Capacity should match the specified value");
    }

    @Test
    void testGetOrCreate_existingLimiter() {
        String ruleId = "existing-rule";
        int capacity = 5;
        int refillRate = 5000;

        // Create first instance
        LocalRateLimiter first = LocalRateLimiter.getOrCreate(ruleId, capacity, refillRate);

        // Get the same instance
        LocalRateLimiter second = LocalRateLimiter.getOrCreate(ruleId, capacity, refillRate);

        assertSame(first, second,
            "Should return the same limiter instance for the same rule ID");
    }

    @Test
    void testClearAll() {
        // Create a few limiters
        LocalRateLimiter.getOrCreate("rule1", 10, 1000);
        LocalRateLimiter.getOrCreate("rule2", 20, 2000);

        // Clear all
        LocalRateLimiter.clearAll();

        // Create new limiter with same ID - should be a new instance
        LocalRateLimiter newLimiter = LocalRateLimiter.getOrCreate("rule1", 10, 1000);

        // If clearAll worked, creating a new limiter should work (no exception)
        assertNotNull(newLimiter, "Should be able to create new limiter after clearAll");
    }

    @Test
    void testTryAcquire_multiplePermits() throws InterruptedException {
        // Create a rate limiter with high refill rate
        // refillRate = 100000 means 100 permits per second
        LocalRateLimiter limiter = LocalRateLimiter.createForRule(10, 100000);

        // Wait a bit to accumulate some permits
        Thread.sleep(100);

        // Should be able to acquire multiple permits
        boolean acquired = limiter.tryAcquire(3);
        assertTrue(acquired, "Should be able to acquire multiple permits after waiting");
    }

    @Test
    void testConstructor_invalidCapacity() {
        assertThrows(IllegalArgumentException.class,
            () -> new LocalRateLimiter(0, 1.0),
            "Should throw for zero capacity");

        assertThrows(IllegalArgumentException.class,
            () -> new LocalRateLimiter(-1, 1.0),
            "Should throw for negative capacity");
    }

    @Test
    void testConstructor_invalidPermitsPerSecond() {
        assertThrows(IllegalArgumentException.class,
            () -> new LocalRateLimiter(10, 0.0),
            "Should throw for zero permitsPerSecond");

        assertThrows(IllegalArgumentException.class,
            () -> new LocalRateLimiter(10, -1.0),
            "Should throw for negative permitsPerSecond");
    }

    @Test
    void testCreateForRule_invalidArguments() {
        assertThrows(IllegalArgumentException.class,
            () -> LocalRateLimiter.createForRule(0, 1000),
            "Should throw for zero capacity");

        assertThrows(IllegalArgumentException.class,
            () -> LocalRateLimiter.createForRule(10, 0),
            "Should throw for zero refillRate");
    }

    @Test
    void testGetOrCreate_invalidRuleId() {
        assertThrows(IllegalArgumentException.class,
            () -> LocalRateLimiter.getOrCreate(null, 10, 1000),
            "Should throw for null ruleId");

        assertThrows(IllegalArgumentException.class,
            () -> LocalRateLimiter.getOrCreate("", 10, 1000),
            "Should throw for empty ruleId");
    }

    @Test
    void testTryAcquire_invalidPermits() {
        LocalRateLimiter limiter = LocalRateLimiter.createForRule(10, 1000);

        assertThrows(IllegalArgumentException.class,
            () -> limiter.tryAcquire(0),
            "Should throw for zero permits");

        assertThrows(IllegalArgumentException.class,
            () -> limiter.tryAcquire(-1),
            "Should throw for negative permits");
    }
}
