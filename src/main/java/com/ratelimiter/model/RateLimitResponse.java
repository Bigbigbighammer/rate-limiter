package com.ratelimiter.model;

/**
 * Represents the HTTP response for rate limit check.
 * Used to format the response sent back to the client.
 */
public class RateLimitResponse {

    private final int code;
    private final String message;
    private final ResponseData data;

    private RateLimitResponse(int code, String message, ResponseData data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public ResponseData getData() {
        return data;
    }

    /**
     * Creates a RateLimitResponse from a RateLimitResult.
     *
     * @param result      the rate limit result
     * @param includeKey  whether to include the rate limit key in the response
     * @return the formatted response
     */
    public static RateLimitResponse from(RateLimitResult result, boolean includeKey) {
        ResponseData data = new ResponseData(
                result.getLimit(),
                result.getRemaining(),
                result.getResetAt(),
                result.getRetryAfter(),
                result.getRuleName(),
                includeKey ? result.getKey() : null
        );

        if (result.isAllowed()) {
            return new RateLimitResponse(0, "success", data);
        } else {
            return new RateLimitResponse(42900, "请求过于频繁，请稍后重试", data);
        }
    }

    /**
     * Nested class containing the response data details.
     */
    public static class ResponseData {
        private final long limit;
        private final long remaining;
        private final long resetAt;
        private final Long retryAfter;
        private final String rule;
        private final String key;

        public ResponseData(long limit, long remaining, long resetAt, Long retryAfter, String rule, String key) {
            this.limit = limit;
            this.remaining = remaining;
            this.resetAt = resetAt;
            this.retryAfter = retryAfter;
            this.rule = rule;
            this.key = key;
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

        public String getRule() {
            return rule;
        }

        public String getKey() {
            return key;
        }
    }

    @Override
    public String toString() {
        return "RateLimitResponse{" +
                "code=" + code +
                ", message='" + message + '\'' +
                ", data=" + data +
                '}';
    }
}
