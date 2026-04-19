package com.ratelimiter.fallback;

import com.google.common.util.concurrent.RateLimiter;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Local rate limiter using Guava's RateLimiter for fallback when Redis is unavailable.
 *
 * <p>This provides a smooth rate limiter that allows some burstiness,
 * making it suitable for fallback scenarios where exact precision is not critical.
 *
 * <p>Thread-safe implementation.
 */
public class LocalRateLimiter {

    /** Cache of limiters indexed by rule ID */
    private static final ConcurrentHashMap<String, LocalRateLimiter> LIMITERS = new ConcurrentHashMap<>();

    /** The underlying Guava rate limiter */
    private final RateLimiter rateLimiter;

    /** The maximum capacity (burst size) */
    private final int capacity;

    /**
     * Creates a new local rate limiter with the specified capacity and permits per second.
     *
     * @param capacity the maximum burst capacity
     * @param permitsPerSecond the rate of permit replenishment
     */
    public LocalRateLimiter(int capacity, double permitsPerSecond) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        if (permitsPerSecond <= 0) {
            throw new IllegalArgumentException("permitsPerSecond must be positive");
        }

        this.capacity = capacity;
        this.rateLimiter = RateLimiter.create(permitsPerSecond);
    }

    /**
     * Attempts to acquire 1 permit from this rate limiter.
     *
     * @return true if the permit was acquired, false otherwise
     */
    public boolean tryAcquire() {
        return rateLimiter.tryAcquire();
    }

    /**
     * Attempts to acquire the specified number of permits from this rate limiter.
     *
     * @param permits the number of permits to acquire
     * @return true if the permits were acquired, false otherwise
     */
    public boolean tryAcquire(int permits) {
        if (permits <= 0) {
            throw new IllegalArgumentException("permits must be positive");
        }
        return rateLimiter.tryAcquire(permits);
    }

    /**
     * Gets the maximum capacity of this rate limiter.
     *
     * @return the capacity
     */
    public int getCapacity() {
        return capacity;
    }

    /**
     * Creates a new local rate limiter for a rule with the given capacity and refill rate.
     *
     * <p>The permits per second is calculated as refillRate / 1000.0, where refillRate
     * is the number of tokens to add per millisecond.
     *
     * @param capacity the maximum burst capacity
     * @param refillRate the rate of token refill (tokens per millisecond)
     * @return a new LocalRateLimiter instance
     */
    public static LocalRateLimiter createForRule(int capacity, int refillRate) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        if (refillRate <= 0) {
            throw new IllegalArgumentException("refillRate must be positive");
        }

        double permitsPerSecond = refillRate / 1000.0;
        return new LocalRateLimiter(capacity, permitsPerSecond);
    }

    /**
     * Gets an existing rate limiter for the given rule ID, or creates a new one if none exists.
     *
     * @param ruleId the rule identifier
     * @param capacity the maximum burst capacity
     * @param refillRate the rate of token refill (tokens per millisecond)
     * @return the existing or newly created LocalRateLimiter
     */
    public static LocalRateLimiter getOrCreate(String ruleId, int capacity, int refillRate) {
        if (ruleId == null || ruleId.isEmpty()) {
            throw new IllegalArgumentException("ruleId must not be null or empty");
        }

        return LIMITERS.computeIfAbsent(ruleId,
            id -> createForRule(capacity, refillRate));
    }

    /**
     * Clears all cached rate limiters.
     *
     * <p>This is primarily useful for testing.
     */
    public static void clearAll() {
        LIMITERS.clear();
    }
}
