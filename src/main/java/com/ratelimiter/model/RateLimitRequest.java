package com.ratelimiter.model;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Represents a rate limit request containing user information, API path, and other request details.
 * This is the input for rate limit checking.
 */
public class RateLimitRequest {

    private final String userId;
    private final String userGroup;
    private final String ip;
    private final String apiPath;
    private final Map<String, String> headers;
    private final Map<String, String> params;
    private final int tokens;

    private RateLimitRequest(Builder builder) {
        this.userId = builder.userId;
        this.userGroup = builder.userGroup;
        this.ip = builder.ip;
        this.apiPath = builder.apiPath;
        this.headers = builder.headers != null ? new HashMap<>(builder.headers) : new HashMap<>();
        this.params = builder.params != null ? new HashMap<>(builder.params) : new HashMap<>();
        this.tokens = builder.tokens;
    }

    public String getUserId() {
        return userId;
    }

    public String getUserGroup() {
        return userGroup;
    }

    public String getIp() {
        return ip;
    }

    public String getApiPath() {
        return apiPath;
    }

    /**
     * Returns an unmodifiable view of the headers map.
     */
    public Map<String, String> getHeaders() {
        return Collections.unmodifiableMap(headers);
    }

    /**
     * Returns an unmodifiable view of the params map.
     */
    public Map<String, String> getParams() {
        return Collections.unmodifiableMap(params);
    }

    public int getTokens() {
        return tokens;
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public String toString() {
        return "RateLimitRequest{" +
                "userId='" + userId + '\'' +
                ", userGroup='" + userGroup + '\'' +
                ", ip='" + ip + '\'' +
                ", apiPath='" + apiPath + '\'' +
                ", headers=" + headers +
                ", params=" + params +
                ", tokens=" + tokens +
                '}';
    }

    public static class Builder {
        private String userId;
        private String userGroup;
        private String ip;
        private String apiPath;
        private Map<String, String> headers;
        private Map<String, String> params;
        private int tokens = 1; // Default value

        public Builder userId(String userId) {
            this.userId = userId;
            return this;
        }

        public Builder userGroup(String userGroup) {
            this.userGroup = userGroup;
            return this;
        }

        public Builder ip(String ip) {
            this.ip = ip;
            return this;
        }

        public Builder apiPath(String apiPath) {
            this.apiPath = apiPath;
            return this;
        }

        public Builder headers(Map<String, String> headers) {
            this.headers = headers;
            return this;
        }

        public Builder params(Map<String, String> params) {
            this.params = params;
            return this;
        }

        public Builder tokens(int tokens) {
            this.tokens = tokens;
            return this;
        }

        public RateLimitRequest build() {
            return new RateLimitRequest(this);
        }
    }
}
