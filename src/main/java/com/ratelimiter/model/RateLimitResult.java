package com.ratelimiter.model;

/**
 * Represents the result of a rate limit check.
 * Contains information about whether the request is allowed,
 * remaining quota, reset time, and rule details.
 */
public class RateLimitResult {

    private final boolean allowed;
    private final long limit;
    private final long remaining;
    private final long resetAt;
    private final Long retryAfter;
    private final String ruleId;
    private final String ruleName;
    private final String key;
    private final String rejectReason;

    private RateLimitResult(Builder builder) {
        this.allowed = builder.allowed;
        this.limit = builder.limit;
        this.remaining = builder.remaining;
        this.resetAt = builder.resetAt;
        this.retryAfter = builder.retryAfter;
        this.ruleId = builder.ruleId;
        this.ruleName = builder.ruleName;
        this.key = builder.key;
        this.rejectReason = builder.rejectReason;
    }

    public boolean isAllowed() {
        return allowed;
    }

    public long getLimit() {
        return limit;
    }

    public long getRemaining() {
        return remaining;
    }

    public long getResetAt() {
        return resetAt;
    }

    public Long getRetryAfter() {
        return retryAfter;
    }

    public String getRuleId() {
        return ruleId;
    }

    public String getRuleName() {
        return ruleName;
    }

    public String getKey() {
        return key;
    }

    public String getRejectReason() {
        return rejectReason;
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public String toString() {
        return "RateLimitResult{" +
                "allowed=" + allowed +
                ", limit=" + limit +
                ", remaining=" + remaining +
                ", resetAt=" + resetAt +
                ", retryAfter=" + retryAfter +
                ", ruleId='" + ruleId + '\'' +
                ", ruleName='" + ruleName + '\'' +
                ", key='" + key + '\'' +
                ", rejectReason='" + rejectReason + '\'' +
                '}';
    }

    public static class Builder {
        private boolean allowed;
        private long limit;
        private long remaining;
        private long resetAt;
        private Long retryAfter;
        private String ruleId;
        private String ruleName;
        private String key;
        private String rejectReason;

        public Builder allowed(boolean allowed) {
            this.allowed = allowed;
            return this;
        }

        public Builder limit(long limit) {
            this.limit = limit;
            return this;
        }

        public Builder remaining(long remaining) {
            this.remaining = remaining;
            return this;
        }

        public Builder resetAt(long resetAt) {
            this.resetAt = resetAt;
            return this;
        }

        public Builder retryAfter(Long retryAfter) {
            this.retryAfter = retryAfter;
            return this;
        }

        public Builder ruleId(String ruleId) {
            this.ruleId = ruleId;
            return this;
        }

        public Builder ruleName(String ruleName) {
            this.ruleName = ruleName;
            return this;
        }

        public Builder key(String key) {
            this.key = key;
            return this;
        }

        public Builder rejectReason(String rejectReason) {
            this.rejectReason = rejectReason;
            return this;
        }

        public RateLimitResult build() {
            return new RateLimitResult(this);
        }
    }
}
