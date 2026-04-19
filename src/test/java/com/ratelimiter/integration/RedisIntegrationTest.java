package com.ratelimiter.integration;

import com.ratelimiter.config.FallbackConfig;
import com.ratelimiter.core.RateLimiterImpl;
import com.ratelimiter.executor.LuaScriptManager;
import com.ratelimiter.executor.RedisExecutor;
import com.ratelimiter.fallback.FallbackManager;
import com.ratelimiter.model.RateLimitRequest;
import com.ratelimiter.model.RateLimitResult;
import com.ratelimiter.response.ResponseBuilder;
import com.ratelimiter.rule.Algorithm;
import com.ratelimiter.rule.Dimension;
import com.ratelimiter.rule.DimensionType;
import com.ratelimiter.rule.MatchStrategy;
import com.ratelimiter.rule.RateLimitRule;
import com.ratelimiter.rule.RuleManagerImpl;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests that verify rate limiting with a real Redis instance.
 * Requires Redis running on localhost:6379.
 */
class RedisIntegrationTest {

    private static RedisExecutor redisExecutor;
    private static LuaScriptManager scriptManager;

    @BeforeAll
    static void setUp() {
        LuaScriptManager placeholder = new LuaScriptManager(script -> "placeholder");

        redisExecutor = new RedisExecutor("localhost", 6379, "", 50, placeholder);

        scriptManager = new LuaScriptManager(script ->
                redisExecutor.getConnection().sync().scriptLoad(script));

        redisExecutor = new RedisExecutor("localhost", 6379, "", 50, scriptManager);
        redisExecutor.init();
    }

    @AfterAll
    static void tearDown() {
        if (redisExecutor != null) {
            try {
                redisExecutor.getConnection().sync().keys("rate_limit:*").forEach(key -> {
                    redisExecutor.getConnection().sync().del(key);
                });
            } catch (Exception ignored) {}
            redisExecutor.shutdown();
        }
    }

    @Test
    @DisplayName("Redis should be available")
    void shouldRedisBeAvailable() {
        assertTrue(redisExecutor.isAvailable());
    }

    @Test
    @DisplayName("Scripts should be loaded")
    void shouldScriptsBeLoaded() {
        assertTrue(scriptManager.isLoaded(Algorithm.TOKEN_BUCKET));
        assertTrue(scriptManager.isLoaded(Algorithm.SLIDING_WINDOW));
        assertTrue(scriptManager.isLoaded(Algorithm.FIXED_WINDOW));
    }

    @Nested
    @DisplayName("Token Bucket Algorithm")
    class TokenBucketTests {

        @Test
        @DisplayName("Should allow request within bucket capacity")
        void shouldAllowWithinCapacity() {
            RateLimitRule rule = RateLimitRule.builder()
                    .ruleId("tb-test-1")
                    .name("Token Bucket Test")
                    .algorithm(Algorithm.TOKEN_BUCKET)
                    .limit(10)
                    .windowSize(1000)
                    .refillRate(1L)
                    .enabled(true)
                    .addDimension(new Dimension(DimensionType.GLOBAL))
                    .build();

            String key = "rate_limit:tb:test:" + System.currentTimeMillis();
            long[] res = redisExecutor.executeRateLimit(rule, key, 1);

            assertEquals(1, res[0], "First request should be allowed");
            assertTrue(res[1] >= 0, "Remaining should be non-negative");
        }

        @Test
        @DisplayName("Should deny when bucket is exhausted")
        void shouldDenyWhenExhausted() {
            RateLimitRule rule = RateLimitRule.builder()
                    .ruleId("tb-test-2")
                    .name("Token Bucket Exhaust Test")
                    .algorithm(Algorithm.TOKEN_BUCKET)
                    .limit(3)
                    .windowSize(1000)
                    .refillRate(0L)
                    .enabled(true)
                    .addDimension(new Dimension(DimensionType.GLOBAL))
                    .build();

            String key = "rate_limit:tb:exhaust:" + System.nanoTime();
            for (int i = 0; i < 3; i++) {
                long[] res = redisExecutor.executeRateLimit(rule, key, 1);
                assertEquals(1, res[0], "Request " + (i + 1) + " should be allowed");
            }

            long[] res = redisExecutor.executeRateLimit(rule, key, 1);
            assertEquals(0, res[0], "Request beyond limit should be denied");
        }
    }

    @Nested
    @DisplayName("Fixed Window Algorithm")
    class FixedWindowTests {

        @Test
        @DisplayName("Should allow within window limit")
        void shouldAllowWithinWindow() {
            RateLimitRule rule = RateLimitRule.builder()
                    .ruleId("fw-test-1")
                    .name("Fixed Window Test")
                    .algorithm(Algorithm.FIXED_WINDOW)
                    .limit(5)
                    .windowSize(10000)
                    .enabled(true)
                    .addDimension(new Dimension(DimensionType.GLOBAL))
                    .build();

            String key = "rate_limit:fw:allow:" + System.nanoTime();
            long[] res = redisExecutor.executeRateLimit(rule, key, 1);
            assertEquals(1, res[0], "Should be allowed");
        }

        @Test
        @DisplayName("Should deny when window limit exceeded")
        void shouldDenyWhenExceeded() {
            RateLimitRule rule = RateLimitRule.builder()
                    .ruleId("fw-test-2")
                    .name("Fixed Window Deny Test")
                    .algorithm(Algorithm.FIXED_WINDOW)
                    .limit(2)
                    .windowSize(10000)
                    .enabled(true)
                    .addDimension(new Dimension(DimensionType.GLOBAL))
                    .build();

            String key = "rate_limit:fw:deny:" + System.nanoTime();
            redisExecutor.executeRateLimit(rule, key, 1);
            redisExecutor.executeRateLimit(rule, key, 1);

            long[] res = redisExecutor.executeRateLimit(rule, key, 1);
            assertEquals(0, res[0], "Third request should be denied");
        }
    }

    @Nested
    @DisplayName("Sliding Window Algorithm")
    class SlidingWindowTests {

        @Test
        @DisplayName("Should allow within sliding window limit")
        void shouldAllowWithinWindow() {
            RateLimitRule rule = RateLimitRule.builder()
                    .ruleId("sw-test-1")
                    .name("Sliding Window Test")
                    .algorithm(Algorithm.SLIDING_WINDOW)
                    .limit(5)
                    .windowSize(10000)
                    .enabled(true)
                    .addDimension(new Dimension(DimensionType.GLOBAL))
                    .build();

            String key = "rate_limit:sw:allow:" + System.nanoTime();
            long[] res = redisExecutor.executeRateLimit(rule, key, 1);
            assertEquals(1, res[0], "Should be allowed");
        }

        @Test
        @DisplayName("Should deny when sliding window limit exceeded")
        void shouldDenyWhenExceeded() {
            RateLimitRule rule = RateLimitRule.builder()
                    .ruleId("sw-test-2")
                    .name("Sliding Window Deny Test")
                    .algorithm(Algorithm.SLIDING_WINDOW)
                    .limit(2)
                    .windowSize(10000)
                    .enabled(true)
                    .addDimension(new Dimension(DimensionType.GLOBAL))
                    .build();

            String key = "rate_limit:sw:deny:" + System.nanoTime();
            redisExecutor.executeRateLimit(rule, key, 1);
            redisExecutor.executeRateLimit(rule, key, 1);

            long[] res = redisExecutor.executeRateLimit(rule, key, 1);
            assertEquals(0, res[0], "Third request should be denied");
        }
    }

    @Nested
    @DisplayName("Full Pipeline with Redis")
    class FullPipelineTests {

        @Test
        @DisplayName("Should run full rate limiter pipeline with Redis")
        void shouldRunFullPipeline() {
            RuleManagerImpl ruleManager = new RuleManagerImpl();
            RateLimitRule rule = RateLimitRule.builder()
                    .ruleId("pipeline-rule")
                    .name("Pipeline Test Rule")
                    .algorithm(Algorithm.FIXED_WINDOW)
                    .limit(100)
                    .windowSize(60000)
                    .enabled(true)
                    .addDimension(new Dimension(DimensionType.USER))
                    .build();
            ruleManager.addRule(rule);
            ruleManager.loadRules();

            FallbackManager fallbackManager = new FallbackManager(new FallbackConfig());
            ResponseBuilder responseBuilder = new ResponseBuilder();

            RateLimiterImpl limiter = new RateLimiterImpl(
                    ruleManager, redisExecutor, fallbackManager, responseBuilder, MatchStrategy.ALL);

            RateLimitRequest request = RateLimitRequest.builder()
                    .userId("pipeline-user-1")
                    .apiPath("/api/test")
                    .tokens(1)
                    .build();

            RateLimitResult result = limiter.check(request);
            assertTrue(result.isAllowed(), "First request should be allowed");
            assertEquals("pipeline-rule", result.getRuleId());
            assertNotNull(result.getKey());
            assertEquals(100, result.getLimit());

            limiter.shutdown(false);
        }

        @Test
        @DisplayName("Should respect rate limit across multiple checks")
        void shouldRespectRateLimitAcrossChecks() {
            RuleManagerImpl ruleManager = new RuleManagerImpl();
            String uniqueRuleId = "multi-check-" + System.currentTimeMillis();
            RateLimitRule rule = RateLimitRule.builder()
                    .ruleId(uniqueRuleId)
                    .name("Multi Check Rule")
                    .algorithm(Algorithm.FIXED_WINDOW)
                    .limit(3)
                    .windowSize(10000)
                    .enabled(true)
                    .addDimension(new Dimension(DimensionType.USER))
                    .build();
            ruleManager.addRule(rule);
            ruleManager.loadRules();

            FallbackManager fallbackManager = new FallbackManager(new FallbackConfig());
            ResponseBuilder responseBuilder = new ResponseBuilder();

            RateLimiterImpl limiter = new RateLimiterImpl(
                    ruleManager, redisExecutor, fallbackManager, responseBuilder, MatchStrategy.ALL);

            String userId = "multi-user-" + System.currentTimeMillis();

            for (int i = 0; i < 3; i++) {
                RateLimitRequest request = RateLimitRequest.builder()
                        .userId(userId)
                        .apiPath("/api/test")
                        .tokens(1)
                        .build();
                RateLimitResult result = limiter.check(request);
                assertTrue(result.isAllowed(), "Request " + (i + 1) + " should be allowed");
            }

            RateLimitRequest request = RateLimitRequest.builder()
                    .userId(userId)
                    .apiPath("/api/test")
                    .tokens(1)
                    .build();
            RateLimitResult result = limiter.check(request);
            assertFalse(result.isAllowed(), "4th request should be denied");

            limiter.shutdown(false);
        }
    }
}
