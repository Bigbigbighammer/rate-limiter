package com.ratelimiter.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for RateLimitResult model class.
 */
class RateLimitResultTest {

    @Test
    @DisplayName("Should build result with all fields")
    void shouldBuildResultWithAllFields() {
        RateLimitResult result = RateLimitResult.builder()
                .allowed(true)
                .limit(100)
                .remaining(95)
                .resetAt(System.currentTimeMillis() + 60000)
                .retryAfter(null)
                .ruleId("rule-001")
                .ruleName("API Rate Limit")
                .key("user:123:/api/test")
                .rejectReason(null)
                .build();

        assertTrue(result.isAllowed());
        assertEquals(100, result.getLimit());
        assertEquals(95, result.getRemaining());
        assertNotNull(result.getResetAt());
        assertNull(result.getRetryAfter());
        assertEquals("rule-001", result.getRuleId());
        assertEquals("API Rate Limit", result.getRuleName());
        assertEquals("user:123:/api/test", result.getKey());
        assertNull(result.getRejectReason());
    }

    @Test
    @DisplayName("Should build rejected result with retryAfter")
    void shouldBuildRejectedResultWithRetryAfter() {
        RateLimitResult result = RateLimitResult.builder()
                .allowed(false)
                .limit(100)
                .remaining(0)
                .resetAt(System.currentTimeMillis() + 60000)
                .retryAfter(60L)
                .ruleId("rule-002")
                .ruleName("Strict Limit")
                .key("ip:192.168.1.1:/api/limited")
                .rejectReason("Rate limit exceeded")
                .build();

        assertFalse(result.isAllowed());
        assertEquals(0, result.getRemaining());
        assertEquals(60L, result.getRetryAfter());
        assertEquals("Rate limit exceeded", result.getRejectReason());
    }

    @Test
    @DisplayName("Should have proper toString method")
    void shouldHaveProperToStringMethod() {
        RateLimitResult result = RateLimitResult.builder()
                .allowed(true)
                .limit(50)
                .remaining(45)
                .resetAt(1234567890L)
                .ruleId("rule-123")
                .ruleName("Test Rule")
                .build();

        String str = result.toString();
        assertTrue(str.contains("allowed=true"));
        assertTrue(str.contains("limit=50"));
        assertTrue(str.contains("remaining=45"));
        assertTrue(str.contains("rule-123"));
        assertTrue(str.contains("Test Rule"));
    }
}
