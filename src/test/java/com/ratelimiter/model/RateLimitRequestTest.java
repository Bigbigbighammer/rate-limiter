package com.ratelimiter.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for RateLimitRequest model class.
 */
class RateLimitRequestTest {

    @Test
    @DisplayName("Should build request with all fields")
    void shouldBuildRequestWithAllFields() {
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "Bearer token");
        headers.put("X-Request-Id", "123");

        Map<String, String> params = new HashMap<>();
        params.put("page", "1");
        params.put("size", "10");

        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user123")
                .userGroup("premium")
                .ip("192.168.1.1")
                .apiPath("/api/v1/users")
                .headers(headers)
                .params(params)
                .tokens(5)
                .build();

        assertEquals("user123", request.getUserId());
        assertEquals("premium", request.getUserGroup());
        assertEquals("192.168.1.1", request.getIp());
        assertEquals("/api/v1/users", request.getApiPath());
        assertEquals(5, request.getTokens());
        assertEquals(2, request.getHeaders().size());
        assertEquals(2, request.getParams().size());
    }

    @Test
    @DisplayName("Should have default tokens value of 1")
    void shouldHaveDefaultTokensValue() {
        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user123")
                .apiPath("/api/test")
                .build();

        assertEquals(1, request.getTokens());
    }

    @Test
    @DisplayName("Should return unmodifiable headers map")
    void shouldReturnUnmodifiableHeadersMap() {
        Map<String, String> headers = new HashMap<>();
        headers.put("Key", "Value");

        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user123")
                .apiPath("/api/test")
                .headers(headers)
                .build();

        assertThrows(UnsupportedOperationException.class, () -> {
            request.getHeaders().put("NewKey", "NewValue");
        });
    }

    @Test
    @DisplayName("Should return unmodifiable params map")
    void shouldReturnUnmodifiableParamsMap() {
        Map<String, String> params = new HashMap<>();
        params.put("key", "value");

        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user123")
                .apiPath("/api/test")
                .params(params)
                .build();

        assertThrows(UnsupportedOperationException.class, () -> {
            request.getParams().put("newKey", "newValue");
        });
    }

    @Test
    @DisplayName("Should return empty map when headers is null")
    void shouldReturnEmptyMapWhenHeadersIsNull() {
        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user123")
                .apiPath("/api/test")
                .headers(null)
                .build();

        assertNotNull(request.getHeaders());
        assertTrue(request.getHeaders().isEmpty());
    }

    @Test
    @DisplayName("Should return empty map when params is null")
    void shouldReturnEmptyMapWhenParamsIsNull() {
        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user123")
                .apiPath("/api/test")
                .params(null)
                .build();

        assertNotNull(request.getParams());
        assertTrue(request.getParams().isEmpty());
    }

    @Test
    @DisplayName("Should return empty map when headers and params not set")
    void shouldReturnEmptyMapWhenHeadersAndParamsNotSet() {
        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user123")
                .apiPath("/api/test")
                .build();

        assertNotNull(request.getHeaders());
        assertTrue(request.getHeaders().isEmpty());
        assertNotNull(request.getParams());
        assertTrue(request.getParams().isEmpty());
    }

    @Test
    @DisplayName("Should support null userId and userGroup")
    void shouldSupportNullUserIdAndUserGroup() {
        RateLimitRequest request = RateLimitRequest.builder()
                .ip("192.168.1.1")
                .apiPath("/api/test")
                .build();

        assertNull(request.getUserId());
        assertNull(request.getUserGroup());
        assertEquals("192.168.1.1", request.getIp());
    }

    @Test
    @DisplayName("Should have proper toString method")
    void shouldHaveProperToStringMethod() {
        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user123")
                .userGroup("premium")
                .ip("192.168.1.1")
                .apiPath("/api/v1/users")
                .tokens(2)
                .build();

        String str = request.toString();
        assertTrue(str.contains("user123"));
        assertTrue(str.contains("premium"));
        assertTrue(str.contains("192.168.1.1"));
        assertTrue(str.contains("/api/v1/users"));
    }

    @Test
    @DisplayName("Builder should allow method chaining")
    void builderShouldAllowMethodChaining() {
        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user1")
                .userGroup("group1")
                .ip("10.0.0.1")
                .apiPath("/test")
                .tokens(10)
                .build();

        assertNotNull(request);
        assertEquals("user1", request.getUserId());
        assertEquals("group1", request.getUserGroup());
        assertEquals("10.0.0.1", request.getIp());
        assertEquals("/test", request.getApiPath());
        assertEquals(10, request.getTokens());
    }

    @Test
    @DisplayName("Original map modifications should not affect request")
    void originalMapModificationsShouldNotAffectRequest() {
        Map<String, String> headers = new HashMap<>();
        headers.put("Key1", "Value1");

        Map<String, String> params = new HashMap<>();
        params.put("param1", "value1");

        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user123")
                .apiPath("/api/test")
                .headers(headers)
                .params(params)
                .build();

        // Modify original maps
        headers.put("Key2", "Value2");
        params.put("param2", "value2");

        // Request should not be affected
        assertEquals(1, request.getHeaders().size());
        assertEquals(1, request.getParams().size());
        assertTrue(request.getHeaders().containsKey("Key1"));
        assertFalse(request.getHeaders().containsKey("Key2"));
    }
}
