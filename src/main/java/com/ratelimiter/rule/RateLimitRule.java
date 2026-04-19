package com.ratelimiter.rule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Represents a complete rate limiting rule with dimensions, algorithm, and limits.
 */
public class RateLimitRule {

    private String ruleId;
    private String name;
    private int priority = 0;
    private List<Dimension> dimensions = new ArrayList<>();
    private Algorithm algorithm;
    private long limit;
    private long windowSize;
    private Long refillRate;
    private Map<String, String> condition;
    private boolean enabled = false;

    /**
     * Default constructor.
     */
    public RateLimitRule() {
    }

    /**
     * Private constructor for builder pattern.
     */
    private RateLimitRule(Builder builder) {
        this.ruleId = builder.ruleId;
        this.name = builder.name;
        this.priority = builder.priority;
        this.dimensions = builder.dimensions != null ? new ArrayList<>(builder.dimensions) : new ArrayList<>();
        this.algorithm = builder.algorithm;
        this.limit = builder.limit;
        this.windowSize = builder.windowSize;
        this.refillRate = builder.refillRate;
        this.condition = builder.condition != null ? new HashMap<>(builder.condition) : null;
        this.enabled = builder.enabled;
    }

    public String getRuleId() {
        return ruleId;
    }

    public void setRuleId(String ruleId) {
        this.ruleId = ruleId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    public List<Dimension> getDimensions() {
        return dimensions;
    }

    public void setDimensions(List<Dimension> dimensions) {
        this.dimensions = dimensions != null ? new ArrayList<>(dimensions) : new ArrayList<>();
    }

    public Algorithm getAlgorithm() {
        return algorithm;
    }

    public void setAlgorithm(Algorithm algorithm) {
        this.algorithm = algorithm;
    }

    public long getLimit() {
        return limit;
    }

    public void setLimit(long limit) {
        this.limit = limit;
    }

    public long getWindowSize() {
        return windowSize;
    }

    public void setWindowSize(long windowSize) {
        this.windowSize = windowSize;
    }

    public Long getRefillRate() {
        return refillRate;
    }

    public void setRefillRate(Long refillRate) {
        this.refillRate = refillRate;
    }

    public Map<String, String> getCondition() {
        return condition != null ? Collections.unmodifiableMap(condition) : null;
    }

    public void setCondition(Map<String, String> condition) {
        this.condition = condition != null ? new HashMap<>(condition) : null;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RateLimitRule that = (RateLimitRule) o;
        return priority == that.priority &&
                limit == that.limit &&
                windowSize == that.windowSize &&
                enabled == that.enabled &&
                Objects.equals(ruleId, that.ruleId) &&
                Objects.equals(name, that.name) &&
                Objects.equals(dimensions, that.dimensions) &&
                algorithm == that.algorithm &&
                Objects.equals(refillRate, that.refillRate) &&
                Objects.equals(condition, that.condition);
    }

    @Override
    public int hashCode() {
        return Objects.hash(ruleId, name, priority, dimensions, algorithm, limit, windowSize, refillRate, condition, enabled);
    }

    @Override
    public String toString() {
        return "RateLimitRule{" +
                "ruleId='" + ruleId + '\'' +
                ", name='" + name + '\'' +
                ", priority=" + priority +
                ", dimensions=" + dimensions +
                ", algorithm=" + algorithm +
                ", limit=" + limit +
                ", windowSize=" + windowSize +
                ", refillRate=" + refillRate +
                ", condition=" + condition +
                ", enabled=" + enabled +
                '}';
    }

    /**
     * Builder class for RateLimitRule.
     */
    public static class Builder {
        private String ruleId;
        private String name;
        private int priority = 0;
        private List<Dimension> dimensions;
        private Algorithm algorithm;
        private long limit;
        private long windowSize;
        private Long refillRate;
        private Map<String, String> condition;
        private boolean enabled = false;

        public Builder ruleId(String ruleId) {
            this.ruleId = ruleId;
            return this;
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder priority(int priority) {
            this.priority = priority;
            return this;
        }

        public Builder dimensions(List<Dimension> dimensions) {
            this.dimensions = dimensions;
            return this;
        }

        public Builder addDimension(Dimension dimension) {
            if (this.dimensions == null) {
                this.dimensions = new ArrayList<>();
            }
            this.dimensions.add(dimension);
            return this;
        }

        public Builder algorithm(Algorithm algorithm) {
            this.algorithm = algorithm;
            return this;
        }

        public Builder limit(long limit) {
            this.limit = limit;
            return this;
        }

        public Builder windowSize(long windowSize) {
            this.windowSize = windowSize;
            return this;
        }

        public Builder refillRate(Long refillRate) {
            this.refillRate = refillRate;
            return this;
        }

        public Builder condition(Map<String, String> condition) {
            this.condition = condition;
            return this;
        }

        public Builder enabled(boolean enabled) {
            this.enabled = enabled;
            return this;
        }

        public RateLimitRule build() {
            return new RateLimitRule(this);
        }
    }
}
