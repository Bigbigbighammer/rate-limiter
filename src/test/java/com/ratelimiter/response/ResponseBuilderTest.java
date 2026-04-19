package com.ratelimiter.response;

import com.ratelimiter.model.RateLimitResponse;
import com.ratelimiter.model.RateLimitResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ResponseBuilderTest {

    @Test
    void shouldBuildAllowedResponse() {
        RateLimitResult result = RateLimitResult.builder()
                .allowed(true)
                .limit(100)
                .remaining(99)
                .resetAt(2000000000L)
                .ruleId("rule-1")
                .ruleName("test-rule")
                .key("rate_limit:rule-1:user:u1")
                .build();

        ResponseBuilder builder = new ResponseBuilder();
        RateLimitResponse response = builder.build(result);

        assertEquals(0, response.getCode());
        assertEquals("success", response.getMessage());
        assertNotNull(response.getData());
        assertEquals(100, response.getData().getLimit());
        assertEquals(99, response.getData().getRemaining());
        assertEquals("test-rule", response.getData().getRule());
        assertNull(response.getData().getKey());
    }

    @Test
    void shouldBuildDeniedResponse() {
        RateLimitResult result = RateLimitResult.builder()
                .allowed(false)
                .limit(10)
                .remaining(0)
                .resetAt(2000000000L)
                .retryAfter(5L)
                .ruleId("rule-2")
                .ruleName("strict-rule")
                .rejectReason("Too many requests")
                .build();

        ResponseBuilder builder = new ResponseBuilder();
        RateLimitResponse response = builder.build(result);

        assertEquals(42900, response.getCode());
        assertTrue(response.getMessage().contains("频繁"));
        assertEquals(0, response.getData().getRemaining());
        assertEquals(5L, response.getData().getRetryAfter());
    }

    @Test
    void shouldIncludeKeyWhenConfigured() {
        RateLimitResult result = RateLimitResult.builder()
                .allowed(true)
                .limit(100)
                .remaining(99)
                .resetAt(2000000000L)
                .ruleId("rule-1")
                .ruleName("test")
                .key("rate_limit:rule-1:user:u1")
                .build();

        ResponseBuilder builder = new ResponseBuilder().includeKey(true);
        RateLimitResponse response = builder.build(result);

        assertEquals("rate_limit:rule-1:user:u1", response.getData().getKey());
    }

    @Test
    void shouldBuildFormattedJson() {
        RateLimitResult result = RateLimitResult.builder()
                .allowed(true)
                .limit(100)
                .remaining(99)
                .resetAt(2000000000L)
                .ruleId("rule-1")
                .ruleName("test-rule")
                .key("k1")
                .build();

        ResponseBuilder builder = new ResponseBuilder().includeKey(true);
        String json = builder.buildFormatted(result);

        assertTrue(json.contains("\"code\":0"));
        assertTrue(json.contains("\"message\":\"success\""));
        assertTrue(json.contains("\"limit\":100"));
        assertTrue(json.contains("\"remaining\":99"));
    }

    @Test
    void shouldReturnJsonContentType() {
        ResponseBuilder builder = new ResponseBuilder();
        assertEquals("application/json", builder.getContentType());
    }

    @Test
    void shouldUseCustomFormatter() {
        RateLimitResponseFormatter custom = new RateLimitResponseFormatter() {
            @Override
            public String format(RateLimitResult result, boolean includeKey) {
                return "CUSTOM:" + result.isAllowed();
            }

            @Override
            public String getContentType() {
                return "text/plain";
            }
        };

        ResponseBuilder builder = new ResponseBuilder().customFormatter(custom);
        RateLimitResult result = RateLimitResult.builder()
                .allowed(true)
                .limit(100)
                .remaining(99)
                .resetAt(2000000000L)
                .ruleId("r1")
                .ruleName("test")
                .build();

        assertEquals("CUSTOM:true", builder.buildFormatted(result));
        assertEquals("text/plain", builder.getContentType());
    }

    @Test
    void shouldEscapeJsonSpecialCharacters() {
        RateLimitResult result = RateLimitResult.builder()
                .allowed(true)
                .limit(100)
                .remaining(99)
                .resetAt(2000000000L)
                .ruleId("r1")
                .ruleName("say \"hello\" and\n bye")
                .build();

        RateLimitResponse response = RateLimitResponse.from(result, false);
        String json = ResponseBuilder.toJson(response);
        assertTrue(json.contains("\\\"hello\\\""));
        assertTrue(json.contains("\\n"));
    }
}
