package com.ratelimiter.util;

import com.ratelimiter.model.RateLimitRequest;
import com.ratelimiter.rule.Dimension;
import com.ratelimiter.rule.DimensionType;
import com.ratelimiter.rule.RateLimitRule;

import java.util.List;

/**
 * Utility class for building Redis keys for rate limiting.
 * Creates consistent key formats across different rate limiting dimensions.
 */
public final class KeyBuilder {

    /**
     * Prefix for all rate limit keys.
     */
    public static final String KEY_PREFIX = "rate_limit";

    /**
     * Separator used between key parts.
     */
    public static final String KEY_SEPARATOR = ":";

    /**
     * Private constructor to prevent instantiation.
     */
    private KeyBuilder() {
    }

    /**
     * Builds a Redis key from rule dimensions and request information.
     * Format: rate_limit:{ruleId}:{dimension1}:{value1}:{dimension2}:{value2}
     *
     * @param rule    the rate limit rule containing dimensions
     * @param request the rate limit request containing dimension values
     * @return the constructed Redis key
     */
    public static String buildKey(RateLimitRule rule, RateLimitRequest request) {
        StringBuilder keyBuilder = new StringBuilder();
        keyBuilder.append(KEY_PREFIX);
        keyBuilder.append(KEY_SEPARATOR);
        keyBuilder.append(rule.getRuleId());

        List<Dimension> dimensions = rule.getDimensions();
        if (dimensions != null && !dimensions.isEmpty()) {
            for (Dimension dimension : dimensions) {
                appendDimension(keyBuilder, dimension, request);
            }
        }

        return keyBuilder.toString();
    }

    /**
     * Appends a dimension to the key builder.
     *
     * @param keyBuilder the key builder to append to
     * @param dimension  the dimension to append
     * @param request    the request containing dimension values
     */
    private static void appendDimension(StringBuilder keyBuilder, Dimension dimension, RateLimitRequest request) {
        DimensionType type = dimension.getType();
        if (type == null) {
            return;
        }

        keyBuilder.append(KEY_SEPARATOR);
        keyBuilder.append(type.name().toLowerCase());

        switch (type) {
            case GLOBAL:
                // GLOBAL dimension has no value, just the key
                break;
            case API:
                keyBuilder.append(KEY_SEPARATOR);
                keyBuilder.append(request.getApiPath() != null ? request.getApiPath() : "");
                break;
            case USER:
                keyBuilder.append(KEY_SEPARATOR);
                keyBuilder.append(request.getUserId() != null ? request.getUserId() : "");
                break;
            case IP:
                keyBuilder.append(KEY_SEPARATOR);
                keyBuilder.append(request.getIp() != null ? request.getIp() : "");
                break;
            case HEADER:
                String headerName = dimension.getHeaderName();
                keyBuilder.append(KEY_SEPARATOR);
                if (headerName != null && request.getHeaders() != null) {
                    String headerValue = request.getHeaders().get(headerName);
                    keyBuilder.append(headerValue != null ? headerValue : "");
                } else {
                    keyBuilder.append("");
                }
                break;
            case PARAM:
                String paramName = dimension.getParamName();
                keyBuilder.append(KEY_SEPARATOR);
                if (paramName != null && request.getParams() != null) {
                    String paramValue = request.getParams().get(paramName);
                    keyBuilder.append(paramValue != null ? paramValue : "");
                } else {
                    keyBuilder.append("");
                }
                break;
            case USER_GROUP:
                // First try to get group from dimension, then from request
                String group = dimension.getGroup();
                if (group == null) {
                    group = request.getUserGroup();
                }
                keyBuilder.append(KEY_SEPARATOR);
                keyBuilder.append(group != null ? group : "");
                break;
            default:
                // Unknown dimension type, just append empty value
                keyBuilder.append(KEY_SEPARATOR);
                break;
        }
    }

    /**
     * Builds a key for the previous sliding window.
     *
     * @param currentKey  the current window key
     * @param windowSize  the window size in milliseconds
     * @param currentTime the current time in milliseconds
     * @return the key for the previous window
     */
    public static String buildSlidingWindowPreviousKey(String currentKey, long windowSize, long currentTime) {
        long previousWindowStart = currentTime - windowSize;
        return buildFixedWindowKey(currentKey, windowSize, previousWindowStart);
    }

    /**
     * Builds a key with window start time for fixed window algorithm.
     *
     * @param baseKey     the base key without window information
     * @param windowSize  the window size in milliseconds
     * @param currentTime the current time in milliseconds
     * @return the key with window start time appended
     */
    public static String buildFixedWindowKey(String baseKey, long windowSize, long currentTime) {
        long windowStart = (currentTime / windowSize) * windowSize;
        return baseKey + KEY_SEPARATOR + windowStart;
    }
}
