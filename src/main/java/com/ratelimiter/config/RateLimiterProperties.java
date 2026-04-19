package com.ratelimiter.config;

import com.ratelimiter.rule.MatchStrategy;
import com.ratelimiter.rule.RateLimitRule;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Top-level configuration properties for the rate limiter.
 * Aggregates all configuration settings including Redis, rules, fallback, and performance.
 */
public class RateLimiterProperties {

    private RedisConfig redis = new RedisConfig();
    private List<RateLimitRule> rules = new ArrayList<>();
    private MatchStrategy matchStrategy = MatchStrategy.ALL;
    private FallbackConfig fallback = new FallbackConfig();
    private PerformanceConfig performance = new PerformanceConfig();
    private ResponseConfig response = new ResponseConfig();

    /**
     * Default constructor.
     */
    public RateLimiterProperties() {
    }

    public RedisConfig getRedis() {
        return redis;
    }

    public void setRedis(RedisConfig redis) {
        this.redis = redis;
    }

    public List<RateLimitRule> getRules() {
        return rules;
    }

    public void setRules(List<RateLimitRule> rules) {
        this.rules = rules != null ? new ArrayList<>(rules) : new ArrayList<>();
    }

    public MatchStrategy getMatchStrategy() {
        return matchStrategy;
    }

    public void setMatchStrategy(MatchStrategy matchStrategy) {
        this.matchStrategy = matchStrategy;
    }

    public FallbackConfig getFallback() {
        return fallback;
    }

    public void setFallback(FallbackConfig fallback) {
        this.fallback = fallback;
    }

    public PerformanceConfig getPerformance() {
        return performance;
    }

    public void setPerformance(PerformanceConfig performance) {
        this.performance = performance;
    }

    public ResponseConfig getResponse() {
        return response;
    }

    public void setResponse(ResponseConfig response) {
        this.response = response;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RateLimiterProperties that = (RateLimiterProperties) o;
        return Objects.equals(redis, that.redis) &&
                Objects.equals(rules, that.rules) &&
                matchStrategy == that.matchStrategy &&
                Objects.equals(fallback, that.fallback) &&
                Objects.equals(performance, that.performance) &&
                Objects.equals(response, that.response);
    }

    @Override
    public int hashCode() {
        return Objects.hash(redis, rules, matchStrategy, fallback, performance, response);
    }

    @Override
    public String toString() {
        return "RateLimiterProperties{" +
                "redis=" + redis +
                ", rules=" + rules +
                ", matchStrategy=" + matchStrategy +
                ", fallback=" + fallback +
                ", performance=" + performance +
                ", response=" + response +
                '}';
    }

    /**
     * Performance optimization configuration.
     */
    public static class PerformanceConfig {
        private boolean pipelineEnabled = true;
        private int pipelineBatchSize = 10;
        private boolean localCacheEnabled = true;

        public PerformanceConfig() {
        }

        public boolean isPipelineEnabled() {
            return pipelineEnabled;
        }

        public void setPipelineEnabled(boolean pipelineEnabled) {
            this.pipelineEnabled = pipelineEnabled;
        }

        public int getPipelineBatchSize() {
            return pipelineBatchSize;
        }

        public void setPipelineBatchSize(int pipelineBatchSize) {
            this.pipelineBatchSize = pipelineBatchSize;
        }

        public boolean isLocalCacheEnabled() {
            return localCacheEnabled;
        }

        public void setLocalCacheEnabled(boolean localCacheEnabled) {
            this.localCacheEnabled = localCacheEnabled;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            PerformanceConfig that = (PerformanceConfig) o;
            return pipelineEnabled == that.pipelineEnabled &&
                    pipelineBatchSize == that.pipelineBatchSize &&
                    localCacheEnabled == that.localCacheEnabled;
        }

        @Override
        public int hashCode() {
            return Objects.hash(pipelineEnabled, pipelineBatchSize, localCacheEnabled);
        }

        @Override
        public String toString() {
            return "PerformanceConfig{" +
                    "pipelineEnabled=" + pipelineEnabled +
                    ", pipelineBatchSize=" + pipelineBatchSize +
                    ", localCacheEnabled=" + localCacheEnabled +
                    '}';
        }
    }

    /**
     * Response formatting configuration.
     */
    public static class ResponseConfig {
        private boolean includeKey = false;
        private String customFormatter;

        public ResponseConfig() {
        }

        public boolean isIncludeKey() {
            return includeKey;
        }

        public void setIncludeKey(boolean includeKey) {
            this.includeKey = includeKey;
        }

        public String getCustomFormatter() {
            return customFormatter;
        }

        public void setCustomFormatter(String customFormatter) {
            this.customFormatter = customFormatter;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            ResponseConfig that = (ResponseConfig) o;
            return includeKey == that.includeKey &&
                    Objects.equals(customFormatter, that.customFormatter);
        }

        @Override
        public int hashCode() {
            return Objects.hash(includeKey, customFormatter);
        }

        @Override
        public String toString() {
            return "ResponseConfig{" +
                    "includeKey=" + includeKey +
                    ", customFormatter='" + customFormatter + '\'' +
                    '}';
        }
    }
}
