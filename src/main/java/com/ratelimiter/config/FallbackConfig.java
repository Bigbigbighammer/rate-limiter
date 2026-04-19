package com.ratelimiter.config;

import java.util.Objects;

/**
 * Fallback configuration for when Redis is unavailable.
 * Defines behavior for degraded operation mode.
 */
public class FallbackConfig {

    private boolean enabled = true;
    private boolean localLimiter = true;
    private int localCapacity = 100;
    private int localRefillRate = 10;
    private String finalStrategy = "PASS";
    private CircuitBreakerConfig circuitBreaker = new CircuitBreakerConfig();

    /**
     * Default constructor.
     */
    public FallbackConfig() {
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isLocalLimiter() {
        return localLimiter;
    }

    public void setLocalLimiter(boolean localLimiter) {
        this.localLimiter = localLimiter;
    }

    public int getLocalCapacity() {
        return localCapacity;
    }

    public void setLocalCapacity(int localCapacity) {
        this.localCapacity = localCapacity;
    }

    public int getLocalRefillRate() {
        return localRefillRate;
    }

    public void setLocalRefillRate(int localRefillRate) {
        this.localRefillRate = localRefillRate;
    }

    public String getFinalStrategy() {
        return finalStrategy;
    }

    public void setFinalStrategy(String finalStrategy) {
        this.finalStrategy = finalStrategy;
    }

    public CircuitBreakerConfig getCircuitBreaker() {
        return circuitBreaker;
    }

    public void setCircuitBreaker(CircuitBreakerConfig circuitBreaker) {
        this.circuitBreaker = circuitBreaker;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        FallbackConfig that = (FallbackConfig) o;
        return enabled == that.enabled &&
                localLimiter == that.localLimiter &&
                localCapacity == that.localCapacity &&
                localRefillRate == that.localRefillRate &&
                Objects.equals(finalStrategy, that.finalStrategy) &&
                Objects.equals(circuitBreaker, that.circuitBreaker);
    }

    @Override
    public int hashCode() {
        return Objects.hash(enabled, localLimiter, localCapacity, localRefillRate, finalStrategy, circuitBreaker);
    }

    @Override
    public String toString() {
        return "FallbackConfig{" +
                "enabled=" + enabled +
                ", localLimiter=" + localLimiter +
                ", localCapacity=" + localCapacity +
                ", localRefillRate=" + localRefillRate +
                ", finalStrategy='" + finalStrategy + '\'' +
                ", circuitBreaker=" + circuitBreaker +
                '}';
    }

    /**
     * Circuit breaker configuration for Redis failure protection.
     */
    public static class CircuitBreakerConfig {
        private boolean enabled = true;
        private int failureThreshold = 5;
        private long resetTimeout = 30000;

        public CircuitBreakerConfig() {
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public int getFailureThreshold() {
            return failureThreshold;
        }

        public void setFailureThreshold(int failureThreshold) {
            this.failureThreshold = failureThreshold;
        }

        public long getResetTimeout() {
            return resetTimeout;
        }

        public void setResetTimeout(long resetTimeout) {
            this.resetTimeout = resetTimeout;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            CircuitBreakerConfig that = (CircuitBreakerConfig) o;
            return enabled == that.enabled &&
                    failureThreshold == that.failureThreshold &&
                    resetTimeout == that.resetTimeout;
        }

        @Override
        public int hashCode() {
            return Objects.hash(enabled, failureThreshold, resetTimeout);
        }

        @Override
        public String toString() {
            return "CircuitBreakerConfig{" +
                    "enabled=" + enabled +
                    ", failureThreshold=" + failureThreshold +
                    ", resetTimeout=" + resetTimeout +
                    '}';
        }
    }
}
