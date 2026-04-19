package com.ratelimiter.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for RateLimitResponse model class.
 */
class RateLimitResponseTest {

    @Test
    @DisplayName("Should create success response when allowed")
    void shouldCreateSuccessResponseWhenAllowed() {
        RateLimitResult result = RateLimitResult.builder()
                .allowed(true)
                .limit(100)
                .remaining(99)
                .resetAt(System.currentTimeMillis() + 60000)
                .ruleId("rule-001")
                .ruleName("API Limit")
                .key("user:123:/api/test")
                .build();

        RateLimitResponse response = RateLimitResponse.from(result, false);

        assertEquals(0, response.getCode());
        assertEquals("success", response.getMessage());
        assertNotNull(response.getData());
        assertEquals(100, response.getData().getLimit());
        assertEquals(99, response.getData().getRemaining());
        assertEquals("API Limit", response.getData().getRule());
        assertNull(response.getData().getKey());
    }

    @Test
    @DisplayName("Should create 429 response when not allowed")
    void shouldCreate429ResponseWhenNotAllowed() {
        RateLimitResult result = RateLimitResult.builder()
                .allowed(false)
                .limit(10)
                .remaining(0)
                .resetAt(System.currentTimeMillis() + 60000)
                .retryAfter(60L)
                .ruleId("rule-002")
                .ruleName("Strict Limit")
                .key("ip:192.168.1.1:/api/test")
                .rejectReason("Rate limit exceeded")
                .build();

        RateLimitResponse response = RateLimitResponse.from(result, false);

        assertEquals(42900, response.getCode());
        assertEquals("请求过于频繁，请稍后重试", response.getMessage());
        assertNotNull(response.getData());
        assertEquals(0, response.getData().getRemaining());
        assertEquals(60L, response.getData().getRetryAfter());
    }

    @Test
    @DisplayName("Should include key when includeKey is true")
    void shouldIncludeKeyWhenIncludeKeyIsTrue() {
        RateLimitResult result = RateLimitResult.builder()
                .allowed(true)
                .limit(100)
                .remaining(50)
                .resetAt(System.currentTimeMillis() + 60000)
                .ruleId("rule-001")
                .ruleName("Test Rule")
                .key("user:123:/api/data")
                .build();

        RateLimitResponse response = RateLimitResponse.from(result, true);

        assertNotNull(response.getData().getKey());
        assertEquals("user:123:/api/data", response.getData().getKey());
    }

    @Test
    @DisplayName("Should not include key when includeKey is false")
    void shouldNotIncludeKeyWhenIncludeKeyIsFalse() {
        RateLimitResult result = RateLimitResult.builder()
                .allowed(true)
                .limit(100)
                .remaining(50)
                .resetAt(System.currentTimeMillis() + 60000)
                .ruleId("rule-001")
                .ruleName("Test Rule")
                .key("user:123:/api/data")
                .build();

        RateLimitResponse response = RateLimitResponse.from(result, false);

        assertNull(response.getData().getKey());
    }

    @Test
    @DisplayName("ResponseData should contain all fields")
    void responseDataShouldContainAllFields() {
        long resetAt = System.currentTimeMillis() + 60000;

        RateLimitResult result = RateLimitResult.builder()
                .allowed(true)
                .limit(200)
                .remaining(150)
                .resetAt(resetAt)
                .retryAfter(30L)
                .ruleId("rule-003")
                .ruleName("Custom Rule")
                .key("test-key")
                .build();

        RateLimitResponse response = RateLimitResponse.from(result, true);
        RateLimitResponse.ResponseData data = response.getData();

        assertEquals(200, data.getLimit());
        assertEquals(150, data.getRemaining());
        assertEquals(resetAt, data.getResetAt());
        assertEquals(30L, data.getRetryAfter());
        assertEquals("Custom Rule", data.getRule());
        assertEquals("test-key", data.getKey());
    }

    @Test
    @DisplayName("Should have proper toString method")
    void shouldHaveProperToStringMethod() {
        RateLimitResult result = RateLimitResult.builder()
                .allowed(false)
                .limit(100)
                .remaining(0)
                .resetAt(1234567890L)
                .ruleName("Test Rule")
                .build();

        RateLimitResponse response = RateLimitResponse.from(result, false);

        String str = response.toString();
        assertTrue(str.contains("code=42900"));
        assertTrue(str.contains("请求过于频繁"));
    }
}
