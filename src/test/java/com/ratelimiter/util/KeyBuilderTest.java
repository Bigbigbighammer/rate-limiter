package com.ratelimiter.util;

import com.ratelimiter.model.RateLimitRequest;
import com.ratelimiter.rule.Dimension;
import com.ratelimiter.rule.DimensionType;
import com.ratelimiter.rule.RateLimitRule;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for KeyBuilder.
 */
class KeyBuilderTest {

    @Test
    void testBuildKey_globalDimension() {
        // Create a rule with GLOBAL dimension
        Dimension globalDimension = new Dimension(DimensionType.GLOBAL);
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("global-rule")
                .dimensions(Arrays.asList(globalDimension))
                .build();

        // Create a request
        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user123")
                .apiPath("/api/test")
                .ip("192.168.1.1")
                .build();

        // Build the key
        String key = KeyBuilder.buildKey(rule, request);

        // Verify: rate_limit:{ruleId}:global (GLOBAL has no value)
        assertEquals("rate_limit:global-rule:global", key);
    }

    @Test
    void testBuildKey_userAndApiDimension() {
        // Create a rule with USER and API dimensions
        Dimension userDimension = new Dimension(DimensionType.USER);
        Dimension apiDimension = new Dimension(DimensionType.API);
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("user-api-rule")
                .dimensions(Arrays.asList(userDimension, apiDimension))
                .build();

        // Create a request
        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user123")
                .apiPath("/api/test")
                .build();

        // Build the key
        String key = KeyBuilder.buildKey(rule, request);

        // Verify: rate_limit:{ruleId}:user:{userId}:api:{apiPath}
        assertEquals("rate_limit:user-api-rule:user:user123:api:/api/test", key);
    }

    @Test
    void testBuildKey_ipDimension() {
        // Create a rule with IP dimension
        Dimension ipDimension = new Dimension(DimensionType.IP);
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("ip-rule")
                .dimensions(Arrays.asList(ipDimension))
                .build();

        // Create a request
        RateLimitRequest request = RateLimitRequest.builder()
                .ip("192.168.1.100")
                .build();

        // Build the key
        String key = KeyBuilder.buildKey(rule, request);

        // Verify: rate_limit:{ruleId}:ip:{ip}
        assertEquals("rate_limit:ip-rule:ip:192.168.1.100", key);
    }

    @Test
    void testBuildKey_userGroupDimension() {
        // Create a rule with USER_GROUP dimension (using dimension's group)
        Dimension userGroupDimension = new Dimension(DimensionType.USER_GROUP);
        userGroupDimension.setGroup("premium");
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("group-rule")
                .dimensions(Arrays.asList(userGroupDimension))
                .build();

        // Create a request
        RateLimitRequest request = RateLimitRequest.builder()
                .userGroup("standard")
                .build();

        // Build the key - should use dimension's group, not request's
        String key = KeyBuilder.buildKey(rule, request);

        // Verify: rate_limit:{ruleId}:user_group:{group}
        assertEquals("rate_limit:group-rule:user_group:premium", key);
    }

    @Test
    void testBuildKey_userGroupDimensionFromRequest() {
        // Create a rule with USER_GROUP dimension (no group in dimension, use request)
        Dimension userGroupDimension = new Dimension(DimensionType.USER_GROUP);
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("group-rule-2")
                .dimensions(Arrays.asList(userGroupDimension))
                .build();

        // Create a request with userGroup
        RateLimitRequest request = RateLimitRequest.builder()
                .userGroup("standard")
                .build();

        // Build the key - should use request's group
        String key = KeyBuilder.buildKey(rule, request);

        // Verify: rate_limit:{ruleId}:user_group:{group}
        assertEquals("rate_limit:group-rule-2:user_group:standard", key);
    }

    @Test
    void testBuildKey_headerDimension() {
        // Create a rule with HEADER dimension
        Dimension headerDimension = new Dimension(DimensionType.HEADER);
        headerDimension.setHeaderName("X-API-Key");
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("header-rule")
                .dimensions(Arrays.asList(headerDimension))
                .build();

        // Create a request with headers
        Map<String, String> headers = new HashMap<>();
        headers.put("X-API-Key", "abc123");
        headers.put("Authorization", "Bearer token");
        RateLimitRequest request = RateLimitRequest.builder()
                .headers(headers)
                .build();

        // Build the key
        String key = KeyBuilder.buildKey(rule, request);

        // Verify: rate_limit:{ruleId}:header:{headerValue}
        assertEquals("rate_limit:header-rule:header:abc123", key);
    }

    @Test
    void testBuildKey_paramDimension() {
        // Create a rule with PARAM dimension
        Dimension paramDimension = new Dimension(DimensionType.PARAM);
        paramDimension.setParamName("version");
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("param-rule")
                .dimensions(Arrays.asList(paramDimension))
                .build();

        // Create a request with params
        Map<String, String> params = new HashMap<>();
        params.put("version", "v2");
        params.put("format", "json");
        RateLimitRequest request = RateLimitRequest.builder()
                .params(params)
                .build();

        // Build the key
        String key = KeyBuilder.buildKey(rule, request);

        // Verify: rate_limit:{ruleId}:param:{paramValue}
        assertEquals("rate_limit:param-rule:param:v2", key);
    }

    @Test
    void testBuildKey_emptyDimensions() {
        // Create a rule with no dimensions
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("simple-rule")
                .build();

        // Create a request
        RateLimitRequest request = RateLimitRequest.builder().build();

        // Build the key
        String key = KeyBuilder.buildKey(rule, request);

        // Verify: just prefix and ruleId
        assertEquals("rate_limit:simple-rule", key);
    }

    @Test
    void testBuildKey_multipleDimensions() {
        // Create a rule with multiple dimensions: USER, API, IP
        Dimension userDimension = new Dimension(DimensionType.USER);
        Dimension apiDimension = new Dimension(DimensionType.API);
        Dimension ipDimension = new Dimension(DimensionType.IP);
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("multi-rule")
                .dimensions(Arrays.asList(userDimension, apiDimension, ipDimension))
                .build();

        // Create a request
        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user456")
                .apiPath("/api/resource")
                .ip("10.0.0.1")
                .build();

        // Build the key
        String key = KeyBuilder.buildKey(rule, request);

        // Verify the composite key
        assertEquals("rate_limit:multi-rule:user:user456:api:/api/resource:ip:10.0.0.1", key);
    }

    @Test
    void testBuildFixedWindowKey() {
        String baseKey = "rate_limit:rule1:user:user123";
        long windowSize = 60000; // 1 minute
        long currentTime = 1700000000000L; // Some timestamp

        String key = KeyBuilder.buildFixedWindowKey(baseKey, windowSize, currentTime);

        // Window start should be floor of currentTime to window boundary
        long expectedWindowStart = (currentTime / windowSize) * windowSize;
        assertEquals(baseKey + ":" + expectedWindowStart, key);
    }

    @Test
    void testBuildSlidingWindowPreviousKey() {
        String currentKey = "rate_limit:rule1:user:user123";
        long windowSize = 60000; // 1 minute
        long currentTime = 1700000000000L; // Some timestamp

        String previousKey = KeyBuilder.buildSlidingWindowPreviousKey(currentKey, windowSize, currentTime);

        // Previous window should start at currentTime - windowSize
        long previousWindowStart = currentTime - windowSize;
        long expectedWindowStart = (previousWindowStart / windowSize) * windowSize;
        assertEquals(currentKey + ":" + expectedWindowStart, previousKey);
    }

    @Test
    void testKeyConstants() {
        assertEquals("rate_limit", KeyBuilder.KEY_PREFIX);
        assertEquals(":", KeyBuilder.KEY_SEPARATOR);
    }
}
