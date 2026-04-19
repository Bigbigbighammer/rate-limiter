package com.ratelimiter.fallback;

import com.ratelimiter.config.FallbackConfig;
import com.ratelimiter.model.RateLimitRequest;
import com.ratelimiter.model.RateLimitResult;
import com.ratelimiter.rule.RateLimitRule;

import java.util.Objects;

/**
 * Manages fallback behavior when Redis is unavailable.
 *
 * <p>This class coordinates between Redis operations and local fallback strategies,
 * using a circuit breaker to track Redis health and switch to local rate limiting
 * when Redis is down.
 *
 * <p>Thread-safe implementation.
 */
public class FallbackManager {

    private final FallbackConfig config;
    private final CircuitBreaker circuitBreaker;

    /**
     * Functional interface for Redis operations that can be executed with fallback support.
     */
    @FunctionalInterface
    public interface RedisOperation {
        /**
         * Executes a Redis operation and returns the result.
         *
         * @return the rate limit result from Redis
         * @throws Exception if the Redis operation fails
         */
        RateLimitResult execute() throws Exception;
    }

    /**
     * Creates a new FallbackManager with the specified configuration.
     *
     * @param config the fallback configuration
     */
    public FallbackManager(FallbackConfig config) {
        Objects.requireNonNull(config, "config must not be null");
        this.config = config;

        FallbackConfig.CircuitBreakerConfig cbConfig = config.getCircuitBreaker();
        if (cbConfig != null && cbConfig.isEnabled()) {
            this.circuitBreaker = new CircuitBreaker(
                cbConfig.getFailureThreshold(),
                cbConfig.getResetTimeout()
            );
        } else {
            // Create a circuit breaker that's always closed (disabled)
            this.circuitBreaker = null;
        }
    }

    /**
     * Determines if fallback should be used based on circuit breaker state.
     *
     * @return true if fallback should be used (circuit is open), false otherwise
     */
    public boolean shouldUseFallback() {
        if (circuitBreaker == null) {
            return false;
        }
        return !circuitBreaker.allowRequest();
    }

    /**
     * Executes a Redis operation with fallback support.
     *
     * <p>Behavior:
     * <ul>
     *   <li>If fallback is disabled: executes the operation directly</li>
     *   <li>If circuit is open: executes fallback instead</li>
     *   <li>On success: records success and returns result</li>
     *   <li>On failure: records failure and executes fallback</li>
     * </ul>
     *
     * @param rule the rate limit rule being applied
     * @param request the rate limit request
     * @param operation the Redis operation to execute
     * @return the rate limit result
     */
    public RateLimitResult executeWithFallback(RateLimitRule rule, RateLimitRequest request,
                                                RedisOperation operation) {
        // If fallback is disabled, just execute the operation
        if (!config.isEnabled()) {
            try {
                return operation.execute();
            } catch (Exception e) {
                // No fallback, return denied result
                return createDeniedResult(rule, "Redis unavailable and fallback disabled");
            }
        }

        // Check if we should use fallback (circuit is open)
        if (shouldUseFallback()) {
            return executeFallback(rule, request);
        }

        // Try to execute Redis operation
        try {
            RateLimitResult result = operation.execute();
            recordSuccess();
            return result;
        } catch (Exception e) {
            recordFailure();
            return executeFallback(rule, request);
        }
    }

    /**
     * Records a successful Redis operation.
     * Delegates to the circuit breaker if enabled.
     */
    public void recordSuccess() {
        if (circuitBreaker != null) {
            circuitBreaker.recordSuccess();
        }
    }

    /**
     * Records a failed Redis operation.
     * Delegates to the circuit breaker if enabled.
     */
    public void recordFailure() {
        if (circuitBreaker != null) {
            circuitBreaker.recordFailure();
        }
    }

    /**
     * Gets the current state of the circuit breaker.
     *
     * @return the circuit breaker state, or CLOSED if circuit breaker is disabled
     */
    public CircuitState getCircuitState() {
        if (circuitBreaker == null) {
            return CircuitState.CLOSED;
        }
        return circuitBreaker.getState();
    }

    /**
     * Executes the fallback strategy when Redis is unavailable.
     *
     * @param rule the rate limit rule being applied
     * @param request the rate limit request
     * @return the fallback rate limit result
     */
    private RateLimitResult executeFallback(RateLimitRule rule, RateLimitRequest request) {
        // Use local rate limiter if enabled
        if (config.isLocalLimiter()) {
            return executeLocalLimiter(rule, request);
        }

        // Otherwise, apply the final strategy
        return applyFinalStrategy(rule, request);
    }

    /**
     * Executes local rate limiting using Guava's RateLimiter.
     *
     * @param rule the rate limit rule being applied
     * @param request the rate limit request
     * @return the local rate limit result
     */
    private RateLimitResult executeLocalLimiter(RateLimitRule rule, RateLimitRequest request) {
        int capacity = config.getLocalCapacity();
        int refillRate = config.getLocalRefillRate();

        // Get or create a local rate limiter for this rule
        LocalRateLimiter localLimiter = LocalRateLimiter.getOrCreate(
            rule.getRuleId(), capacity, refillRate
        );

        // Try to acquire tokens
        int tokens = request.getTokens();
        boolean allowed = tokens > 0 ? localLimiter.tryAcquire(tokens) : localLimiter.tryAcquire();

        long now = System.currentTimeMillis();
        long resetAt = now + rule.getWindowSize();

        String ruleName = rule.getName() != null ? rule.getName() + " (local)" : "Unknown (local)";

        if (allowed) {
            return RateLimitResult.builder()
                .allowed(true)
                .limit(capacity)
                .remaining(capacity - tokens)
                .resetAt(resetAt)
                .retryAfter(0L)
                .ruleId(rule.getRuleId())
                .ruleName(ruleName)
                .build();
        } else {
            return RateLimitResult.builder()
                .allowed(false)
                .limit(capacity)
                .remaining(0)
                .resetAt(resetAt)
                .retryAfter(1L)
                .ruleId(rule.getRuleId())
                .ruleName(ruleName)
                .rejectReason("Rate limit exceeded (local fallback)")
                .build();
        }
    }

    /**
     * Applies the final fallback strategy when local limiter is disabled.
     *
     * @param rule the rate limit rule being applied
     * @param request the rate limit request
     * @return the result based on the configured strategy
     */
    private RateLimitResult applyFinalStrategy(RateLimitRule rule, RateLimitRequest request) {
        String strategy = config.getFinalStrategy();
        long now = System.currentTimeMillis();
        long resetAt = now + rule.getWindowSize();

        boolean allowed = "PASS".equalsIgnoreCase(strategy);

        return RateLimitResult.builder()
            .allowed(allowed)
            .limit(rule.getLimit())
            .remaining(allowed ? rule.getLimit() - request.getTokens() : 0)
            .resetAt(resetAt)
            .retryAfter(allowed ? 0L : 1L)
            .ruleId(rule.getRuleId())
            .ruleName(rule.getName())
            .rejectReason(allowed ? null : "Rate limit denied (fallback strategy)")
            .build();
    }

    /**
     * Creates a denied result when both Redis and fallback fail.
     *
     * @param rule the rate limit rule
     * @param reason the denial reason
     * @return a denied rate limit result
     */
    private RateLimitResult createDeniedResult(RateLimitRule rule, String reason) {
        return RateLimitResult.builder()
            .allowed(false)
            .limit(rule.getLimit())
            .remaining(0)
            .resetAt(System.currentTimeMillis() + rule.getWindowSize())
            .retryAfter(1L)
            .ruleId(rule.getRuleId())
            .ruleName(rule.getName())
            .rejectReason(reason)
            .build();
    }
}
