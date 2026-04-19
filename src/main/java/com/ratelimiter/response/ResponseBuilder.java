package com.ratelimiter.response;

import com.ratelimiter.model.RateLimitResponse;
import com.ratelimiter.model.RateLimitResult;

/**
 * Builds formatted responses from rate limit results.
 * Supports JSON and extensible custom formats.
 */
public class ResponseBuilder {

    private boolean includeKey = false;
    private RateLimitResponseFormatter customFormatter;

    /**
     * Creates a new ResponseBuilder with default settings.
     */
    public ResponseBuilder() {
    }

    /**
     * Sets whether to include the rate limit key in responses.
     *
     * @param includeKey true to include the key
     * @return this builder for chaining
     */
    public ResponseBuilder includeKey(boolean includeKey) {
        this.includeKey = includeKey;
        return this;
    }

    /**
     * Sets a custom response formatter.
     *
     * @param formatter the custom formatter
     * @return this builder for chaining
     */
    public ResponseBuilder customFormatter(RateLimitResponseFormatter formatter) {
        this.customFormatter = formatter;
        return this;
    }

    /**
     * Builds a RateLimitResponse from a RateLimitResult.
     *
     * @param result the rate limit result
     * @return the formatted response
     */
    public RateLimitResponse build(RateLimitResult result) {
        return RateLimitResponse.from(result, includeKey);
    }

    /**
     * Builds a formatted string response from a RateLimitResult.
     * Uses the custom formatter if set, otherwise returns JSON.
     *
     * @param result the rate limit result
     * @return the formatted response string
     */
    public String buildFormatted(RateLimitResult result) {
        RateLimitResponse response = build(result);
        if (customFormatter != null) {
            return customFormatter.format(result, includeKey);
        }
        return toJson(response);
    }

    /**
     * Gets the response content type based on the configured formatter.
     *
     * @return the MIME content type
     */
    public String getContentType() {
        if (customFormatter != null) {
            return customFormatter.getContentType();
        }
        return "application/json";
    }

    /**
     * Converts a RateLimitResponse to a JSON string.
     *
     * @param response the response to convert
     * @return the JSON string
     */
    static String toJson(RateLimitResponse response) {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"code\":").append(response.getCode()).append(",");
        sb.append("\"message\":\"").append(escapeJson(response.getMessage())).append("\"");

        if (response.getData() != null) {
            sb.append(",\"data\":{");
            RateLimitResponse.ResponseData data = response.getData();

            sb.append("\"limit\":").append(data.getLimit()).append(",");
            sb.append("\"remaining\":").append(data.getRemaining()).append(",");
            sb.append("\"resetAt\":").append(data.getResetAt()).append(",");

            if (data.getRetryAfter() != null) {
                sb.append("\"retryAfter\":").append(data.getRetryAfter()).append(",");
            }

            if (data.getRule() != null) {
                sb.append("\"rule\":\"").append(escapeJson(data.getRule())).append("\",");
            }

            if (data.getKey() != null) {
                sb.append("\"key\":\"").append(escapeJson(data.getKey())).append("\"");
            }

            // Remove trailing comma if last field was comma-terminated
            if (sb.charAt(sb.length() - 1) == ',') {
                sb.deleteCharAt(sb.length() - 1);
            }

            sb.append("}");
        }

        sb.append("}");
        return sb.toString();
    }

    /**
     * Escapes special characters in a JSON string value.
     */
    private static String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
