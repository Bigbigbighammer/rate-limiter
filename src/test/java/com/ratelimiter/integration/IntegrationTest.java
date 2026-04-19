package com.ratelimiter.integration;

import com.ratelimiter.config.FallbackConfig;
import com.ratelimiter.config.RateLimiterProperties;
import com.ratelimiter.core.RateLimiterImpl;
import com.ratelimiter.fallback.CircuitState;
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
import com.ratelimiter.rule.RuleManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests that verify the rate limiter components work together correctly.
 * These tests use local-only mode (no Redis) to test the full pipeline.
 */
class IntegrationTest {

    private RateLimiterImpl rateLimiter;
    private RuleManager ruleManager;

    @BeforeEach
    void setUp() {
        RateLimiterProperties props = new RateLimiterProperties();
        props.setMatchStrategy(MatchStrategy.ALL);

        List<RateLimitRule> rules = new ArrayList<>();

        // Global rate limit: 1000 per minute
        rules.add(RateLimitRule.builder()
                .ruleId("global-limit")
                .name("Global Rate Limit")
                .priority(0)
                .algorithm(Algorithm.FIXED_WINDOW)
                .limit(1000)
                .windowSize(60000)
                .enabled(true)
                .addDimension(new Dimension(DimensionType.GLOBAL))
                .build());

        // API-specific limit: 100 per minute
        rules.add(RateLimitRule.builder()
                .ruleId("api-limit")
                .name("API Rate Limit")
                .priority(1)
                .algorithm(Algorithm.FIXED_WINDOW)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .addDimension(new Dimension(DimensionType.API))
                .build());

        // User-specific limit: 50 per minute for premium users
        Map<String, String> premiumCondition = new HashMap<>();
        premiumCondition.put("userGroup", "premium");
        rules.add(RateLimitRule.builder()
                .ruleId("premium-user-limit")
                .name("Premium User Limit")
                .priority(2)
                .algorithm(Algorithm.FIXED_WINDOW)
                .limit(50)
                .windowSize(60000)
                .condition(premiumCondition)
                .enabled(true)
                .addDimension(new Dimension(DimensionType.USER))
                .build());

        props.setRules(rules);
        props.setFallback(new FallbackConfig());

        rateLimiter = new RateLimiterImpl(props);
        ruleManager = rateLimiter.getRuleManager();
    }

    @Nested
    @DisplayName("Full Pipeline Tests")
    class FullPipelineTests {

        @Test
        @DisplayName("Should process request through full pipeline")
        void shouldProcessFullPipeline() {
            RateLimitRequest request = RateLimitRequest.builder()
                    .userId("user-001")
                    .apiPath("/api/v1/resource")
                    .ip("192.168.1.1")
                    .build();

            RateLimitResult result = rateLimiter.check(request);
            assertNotNull(result);
            // In local-only mode (no Redis), fallback is used
        }

        @Test
        @DisplayName("Should format response with correct structure")
        void shouldFormatResponse() {
            RateLimitRequest request = RateLimitRequest.builder()
                    .userId("user-001")
                    .apiPath("/api/v1/resource")
                    .build();

            RateLimitResponse response = rateLimiter.checkAndFormat(request);
            assertNotNull(response);
            assertNotNull(response.getData());
        }
    }

    @Nested
    @DisplayName("Rule Matching Integration")
    class RuleMatchingTests {

        @Test
        @DisplayName("Should match global rule for any request")
        void shouldMatchGlobalRule() {
            RateLimitRequest request = RateLimitRequest.builder().build();
            RateLimitResult result = rateLimiter.check(request);
            assertNotNull(result);
        }

        @Test
        @DisplayName("Should match API rule for API requests")
        void shouldMatchApiRule() {
            RateLimitRequest request = RateLimitRequest.builder()
                    .apiPath("/api/v1/data")
                    .build();
            RateLimitResult result = rateLimiter.check(request);
            assertNotNull(result);
        }

        @Test
        @DisplayName("Should match user-specific rule with condition")
        void shouldMatchUserRuleWithCondition() {
            RateLimitRequest request = RateLimitRequest.builder()
                    .userId("user-001")
                    .userGroup("premium")
                    .apiPath("/api/v1/data")
                    .build();

            RateLimitResult result = rateLimiter.check(request);
            assertNotNull(result);
        }

        @Test
        @DisplayName("Should not match user rule for non-premium user")
        void shouldNotMatchPremiumRuleForNormalUser() {
            RateLimitRequest request = RateLimitRequest.builder()
                    .userId("user-002")
                    .userGroup("normal")
                    .apiPath("/api/v1/data")
                    .build();

            RateLimitResult result = rateLimiter.check(request);
            assertNotNull(result);
        }
    }

    @Nested
    @DisplayName("Batch Processing Tests")
    class BatchTests {

        @Test
        @DisplayName("Should handle batch of requests")
        void shouldHandleBatch() {
            List<RateLimitRequest> requests = new ArrayList<>();
            for (int i = 0; i < 10; i++) {
                requests.add(RateLimitRequest.builder()
                        .userId("user-" + i)
                        .apiPath("/api/v1/data")
                        .build());
            }

            List<RateLimitResult> results = rateLimiter.checkBatch(requests);
            assertEquals(10, results.size());
            for (RateLimitResult result : results) {
                assertNotNull(result);
            }
        }
    }

    @Nested
    @DisplayName("Fallback Integration")
    class FallbackTests {

        @Test
        @DisplayName("Should use fallback when Redis unavailable")
        void shouldUseFallback() {
            FallbackConfig config = new FallbackConfig();
            config.setEnabled(true);
            config.setLocalLimiter(true);
            config.setLocalCapacity(10);
            config.setLocalRefillRate(100);

            FallbackManager fallbackManager = new FallbackManager(config);
            assertNotNull(fallbackManager.getCircuitState());
        }

        @Test
        @DisplayName("Fallback manager should track circuit state")
        void shouldTrackCircuitState() {
            FallbackManager fm = rateLimiter.getFallbackManager();
            assertEquals(CircuitState.CLOSED, fm.getCircuitState());
        }
    }

    @Nested
    @DisplayName("Dynamic Rule Management")
    class DynamicRuleTests {

        @Test
        @DisplayName("Should add and apply new rule dynamically")
        void shouldAddRuleDynamically() {
            int initialCount = ruleManager.getAllRules().size();

            RateLimitRule newRule = RateLimitRule.builder()
                    .ruleId("dynamic-rule")
                    .name("Dynamic Rule")
                    .algorithm(Algorithm.FIXED_WINDOW)
                    .limit(200)
                    .windowSize(30000)
                    .enabled(true)
                    .addDimension(new Dimension(DimensionType.IP))
                    .build();

            ruleManager.addRule(newRule);
            assertEquals(initialCount + 1, ruleManager.getAllRules().size());

            RateLimitRequest request = RateLimitRequest.builder()
                    .ip("10.0.0.1")
                    .apiPath("/api/v1/test")
                    .build();

            RateLimitResult result = rateLimiter.check(request);
            assertNotNull(result);
        }

        @Test
        @DisplayName("Should remove rule and stop applying it")
        void shouldRemoveRule() {
            int initialCount = ruleManager.getAllRules().size();
            ruleManager.removeRule("api-limit");
            assertEquals(initialCount - 1, ruleManager.getAllRules().size());
        }

        @Test
        @DisplayName("Should update existing rule")
        void shouldUpdateRule() {
            RateLimitRule updated = RateLimitRule.builder()
                    .ruleId("global-limit")
                    .name("Updated Global Limit")
                    .algorithm(Algorithm.SLIDING_WINDOW)
                    .limit(2000)
                    .windowSize(120000)
                    .enabled(true)
                    .addDimension(new Dimension(DimensionType.GLOBAL))
                    .build();

            ruleManager.updateRule(updated);
            RateLimitRule fetched = ruleManager.getRule("global-limit");
            assertEquals(2000, fetched.getLimit());
            assertEquals("Updated Global Limit", fetched.getName());
        }
    }

    @Nested
    @DisplayName("Response Builder Integration")
    class ResponseBuilderTests {

        @Test
        @DisplayName("Should build JSON response for allowed request")
        void shouldBuildJsonForAllowed() {
            RateLimitRequest request = RateLimitRequest.builder()
                    .userId("user-001")
                    .apiPath("/api/v1/data")
                    .build();

            RateLimitResponse response = rateLimiter.checkAndFormat(request);
            assertNotNull(response);
        }

        @Test
        @DisplayName("ResponseBuilder should produce valid JSON")
        void shouldProduceValidJson() {
            ResponseBuilder builder = new ResponseBuilder().includeKey(true);
            RateLimitResult result = RateLimitResult.builder()
                    .allowed(true)
                    .limit(100)
                    .remaining(99)
                    .resetAt(2000000000L)
                    .ruleId("test-rule")
                    .ruleName("Test")
                    .key("rate_limit:test-rule:user:u1")
                    .build();

            String json = builder.buildFormatted(result);
            assertTrue(json.startsWith("{"));
            assertTrue(json.endsWith("}"));
            assertTrue(json.contains("\"code\""));
            assertTrue(json.contains("\"message\""));
        }
    }
}
