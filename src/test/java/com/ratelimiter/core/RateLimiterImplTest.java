package com.ratelimiter.core;

import com.ratelimiter.config.FallbackConfig;
import com.ratelimiter.config.RateLimiterProperties;
import com.ratelimiter.fallback.FallbackManager;
import com.ratelimiter.model.RateLimitRequest;
import com.ratelimiter.model.RateLimitResponse;
import com.ratelimiter.model.RateLimitResult;
import com.ratelimiter.response.ResponseBuilder;
import com.ratelimiter.rule.Algorithm;
import com.ratelimiter.rule.Dimension;
import com.ratelimiter.rule.DimensionType;
import com.ratelimiter.rule.MatchStrategy;
import com.ratelimiter.rule.RateLimitRule;
import com.ratelimiter.rule.RuleManagerImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RateLimiterImplTest {

    private RuleManagerImpl ruleManager;
    private FallbackManager fallbackManager;
    private ResponseBuilder responseBuilder;
    private RateLimiterImpl rateLimiter;

    @BeforeEach
    void setUp() {
        ruleManager = new RuleManagerImpl();
        fallbackManager = new FallbackManager(new FallbackConfig());
        responseBuilder = new ResponseBuilder();

        rateLimiter = new RateLimiterImpl(
                ruleManager, null, fallbackManager, responseBuilder, MatchStrategy.ALL);
    }

    @Test
    void shouldReturnNoRuleResultWhenNoRulesMatch() {
        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user1")
                .apiPath("/api/test")
                .build();

        RateLimitResult result = rateLimiter.check(request);

        assertTrue(result.isAllowed());
        assertNull(result.getRuleId());
    }

    @Test
    void shouldReturnErrorForNullRequest() {
        RateLimitResult result = rateLimiter.check(null);
        assertFalse(result.isAllowed());
        assertEquals("Request is null", result.getRejectReason());
    }

    @Test
    void shouldCheckSpecificRuleById() {
        addTestRule("rule-1", "/api/test", 100, 60000);
        ruleManager.loadRules();

        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user1")
                .apiPath("/api/test")
                .build();

        RateLimitResult result = rateLimiter.check(request, "rule-1");
        assertNotNull(result);
    }

    @Test
    void shouldReturnNoRuleForUnknownRuleId() {
        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user1")
                .apiPath("/api/test")
                .build();

        RateLimitResult result = rateLimiter.check(request, "nonexistent");
        assertTrue(result.isAllowed());
    }

    @Test
    void shouldHandleBatchCheck() {
        addTestRule("rule-1", "/api/test", 100, 60000);
        ruleManager.loadRules();

        RateLimitRequest req1 = RateLimitRequest.builder()
                .userId("user1").apiPath("/api/test").build();
        RateLimitRequest req2 = RateLimitRequest.builder()
                .userId("user2").apiPath("/api/test").build();

        List<RateLimitResult> results = rateLimiter.checkBatch(Arrays.asList(req1, req2));
        assertEquals(2, results.size());
    }

    @Test
    void shouldHandleEmptyBatch() {
        List<RateLimitResult> results = rateLimiter.checkBatch(Collections.emptyList());
        assertTrue(results.isEmpty());
    }

    @Test
    void shouldHandleNullBatch() {
        List<RateLimitResult> results = rateLimiter.checkBatch(null);
        assertTrue(results.isEmpty());
    }

    @Test
    void shouldFormatResponse() {
        addTestRule("rule-1", "/api/test", 100, 60000);
        ruleManager.loadRules();

        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user1")
                .apiPath("/api/test")
                .build();

        RateLimitResponse response = rateLimiter.checkAndFormat(request);
        assertNotNull(response);
    }

    @Test
    void shouldCreateFromProperties() {
        RateLimiterProperties props = new RateLimiterProperties();
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("prop-rule")
                .name("Property Rule")
                .algorithm(Algorithm.FIXED_WINDOW)
                .limit(50)
                .windowSize(1000)
                .enabled(true)
                .addDimension(new Dimension(DimensionType.API))
                .build();
        props.setRules(Collections.singletonList(rule));

        RateLimiterImpl limiter = new RateLimiterImpl(props);
        assertNotNull(limiter.getRuleManager());
        assertNotNull(limiter.getFallbackManager());

        limiter.shutdown();
    }

    @Test
    void shouldRejectNullProperties() {
        assertThrows(NullPointerException.class, () -> new RateLimiterImpl((RateLimiterProperties) null));
    }

    private void addTestRule(String ruleId, String apiPattern, long limit, long windowSize) {
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId(ruleId)
                .name("Test Rule " + ruleId)
                .algorithm(Algorithm.FIXED_WINDOW)
                .limit(limit)
                .windowSize(windowSize)
                .enabled(true)
                .addDimension(new Dimension(DimensionType.API))
                .build();
        ruleManager.addRule(rule);
    }
}
