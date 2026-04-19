package com.ratelimiter.core;

import com.ratelimiter.config.FallbackConfig;
import com.ratelimiter.config.RateLimiterProperties;
import com.ratelimiter.executor.RedisExecutor;
import com.ratelimiter.fallback.FallbackManager;
import com.ratelimiter.model.RateLimitRequest;
import com.ratelimiter.model.RateLimitResponse;
import com.ratelimiter.model.RateLimitResult;
import com.ratelimiter.response.ResponseBuilder;
import com.ratelimiter.rule.MatchStrategy;
import com.ratelimiter.rule.RateLimitRule;
import com.ratelimiter.rule.RuleManager;
import com.ratelimiter.rule.RuleManagerImpl;
import com.ratelimiter.util.KeyBuilder;
import com.ratelimiter.util.TimeUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Core implementation of the rate limiter.
 * Orchestrates rule matching, Redis execution, fallback management, and response building.
 */
public class RateLimiterImpl implements RateLimiter {

    private static final Logger logger = LoggerFactory.getLogger(RateLimiterImpl.class);

    private final RuleManager ruleManager;
    private final RedisExecutor redisExecutor;
    private final FallbackManager fallbackManager;
    private final ResponseBuilder responseBuilder;
    private final MatchStrategy matchStrategy;

    /**
     * Creates a new RateLimiterImpl from the given properties.
     *
     * @param properties the rate limiter configuration
     */
    public RateLimiterImpl(RateLimiterProperties properties) {
        Objects.requireNonNull(properties, "properties must not be null");

        this.ruleManager = new RuleManagerImpl();
        this.matchStrategy = properties.getMatchStrategy() != null
                ? properties.getMatchStrategy() : MatchStrategy.ALL;

        RateLimiterProperties.ResponseConfig responseConfig = properties.getResponse();
        this.responseBuilder = new ResponseBuilder()
                .includeKey(responseConfig != null && responseConfig.isIncludeKey());

        FallbackConfig fallbackConfig = properties.getFallback() != null
                ? properties.getFallback() : new FallbackConfig();
        this.fallbackManager = new FallbackManager(fallbackConfig);

        // RedisExecutor is optional — may be null for local-only mode
        this.redisExecutor = null;

        // Load configured rules
        loadRulesFromConfig(properties);
    }

    /**
     * Creates a new RateLimiterImpl with explicit dependencies.
     *
     * @param ruleManager     the rule manager
     * @param redisExecutor   the Redis executor (may be null for local-only mode)
     * @param fallbackManager the fallback manager
     * @param responseBuilder the response builder
     * @param matchStrategy   the rule match strategy
     */
    public RateLimiterImpl(RuleManager ruleManager, RedisExecutor redisExecutor,
                           FallbackManager fallbackManager, ResponseBuilder responseBuilder,
                           MatchStrategy matchStrategy) {
        this.ruleManager = Objects.requireNonNull(ruleManager, "ruleManager must not be null");
        this.redisExecutor = redisExecutor;
        this.fallbackManager = Objects.requireNonNull(fallbackManager, "fallbackManager must not be null");
        this.responseBuilder = Objects.requireNonNull(responseBuilder, "responseBuilder must not be null");
        this.matchStrategy = matchStrategy != null ? matchStrategy : MatchStrategy.ALL;
    }

    @Override
    public RateLimitResult check(RateLimitRequest request) {
        if (request == null) {
            return createErrorResult("Request is null");
        }

        List<RateLimitRule> matchedRules = ruleManager.matchRules(request);
        if (matchedRules.isEmpty()) {
            return createNoRuleResult();
        }

        List<RateLimitRule> rulesToApply = selectRules(matchedRules);
        return applyRules(rulesToApply, request);
    }

    @Override
    public RateLimitResponse checkAndFormat(RateLimitRequest request) {
        RateLimitResult result = check(request);
        return responseBuilder.build(result);
    }

    @Override
    public RateLimitResult check(RateLimitRequest request, String ruleId) {
        if (request == null) {
            return createErrorResult("Request is null");
        }

        RateLimitRule rule = ruleManager.getRule(ruleId);
        if (rule == null || !rule.isEnabled()) {
            return createNoRuleResult();
        }

        return applyRule(rule, request);
    }

    @Override
    public List<RateLimitResult> checkBatch(List<RateLimitRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return Collections.emptyList();
        }

        List<RateLimitResult> results = new ArrayList<>(requests.size());
        for (RateLimitRequest request : requests) {
            results.add(check(request));
        }
        return results;
    }

    /**
     * Gets the rule manager for dynamic rule management.
     *
     * @return the rule manager
     */
    public RuleManager getRuleManager() {
        return ruleManager;
    }

    /**
     * Gets the fallback manager.
     *
     * @return the fallback manager
     */
    public FallbackManager getFallbackManager() {
        return fallbackManager;
    }

    /**
     * Shuts down the rate limiter and releases resources.
     * @param shutdownRedis if true, also shuts down the Redis executor
     */
    public void shutdown(boolean shutdownRedis) {
        if (shutdownRedis && redisExecutor != null) {
            redisExecutor.shutdown();
        }
        logger.info("RateLimiter shut down");
    }

    /**
     * Shuts down the rate limiter and releases all resources including Redis.
     */
    public void shutdown() {
        shutdown(true);
    }

    private List<RateLimitRule> selectRules(List<RateLimitRule> matchedRules) {
        switch (matchStrategy) {
            case FIRST:
                return Collections.singletonList(matchedRules.get(0));
            case STRICT:
                RateLimitRule strictest = matchedRules.stream()
                        .min((r1, r2) -> Long.compare(r1.getLimit(), r2.getLimit()))
                        .orElse(matchedRules.get(0));
                return Collections.singletonList(strictest);
            case ALL:
            default:
                return matchedRules;
        }
    }

    private RateLimitResult applyRules(List<RateLimitRule> rules, RateLimitRequest request) {
        RateLimitResult lastResult = null;
        for (RateLimitRule rule : rules) {
            lastResult = applyRule(rule, request);
            if (!lastResult.isAllowed()) {
                return lastResult;
            }
        }
        return lastResult;
    }

    private RateLimitResult applyRule(RateLimitRule rule, RateLimitRequest request) {
        String key = KeyBuilder.buildKey(rule, request);

        if (redisExecutor != null) {
            return executeWithFallback(rule, request, key);
        }
        // Local-only mode: use fallback manager directly
        return fallbackManager.executeWithFallback(rule, request, () -> {
            throw new UnsupportedOperationException("Redis not configured");
        });
    }

    private RateLimitResult executeWithFallback(RateLimitRule rule, RateLimitRequest request,
                                                 String key) {
        return fallbackManager.executeWithFallback(rule, request, () -> {
            long[] redisResult = redisExecutor.executeRateLimit(rule, key, request.getTokens());
            boolean allowed = redisResult[0] == 1;
            long remaining = redisResult.length > 1 ? redisResult[1] : 0;
            long now = TimeUtils.currentTimeMillis();
            long resetAt = now + rule.getWindowSize();

            return RateLimitResult.builder()
                    .allowed(allowed)
                    .limit(rule.getLimit())
                    .remaining(remaining)
                    .resetAt(resetAt)
                    .retryAfter(allowed ? 0L : rule.getWindowSize() / 1000)
                    .ruleId(rule.getRuleId())
                    .ruleName(rule.getName())
                    .key(key)
                    .rejectReason(allowed ? null : "Rate limit exceeded")
                    .build();
        });
    }

    private void loadRulesFromConfig(RateLimiterProperties properties) {
        List<RateLimitRule> rules = properties.getRules();
        if (rules != null) {
            for (RateLimitRule rule : rules) {
                if (rule.isEnabled()) {
                    ruleManager.addRule(rule);
                }
            }
        }
        ((RuleManagerImpl) ruleManager).loadRules();
    }

    private RateLimitResult createNoRuleResult() {
        return RateLimitResult.builder()
                .allowed(true)
                .limit(0)
                .remaining(0)
                .resetAt(0)
                .ruleId(null)
                .ruleName(null)
                .rejectReason("No matching rule found")
                .build();
    }

    private RateLimitResult createErrorResult(String reason) {
        return RateLimitResult.builder()
                .allowed(false)
                .limit(0)
                .remaining(0)
                .resetAt(0)
                .rejectReason(reason)
                .build();
    }
}
