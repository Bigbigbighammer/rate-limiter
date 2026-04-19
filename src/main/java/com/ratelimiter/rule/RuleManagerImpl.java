package com.ratelimiter.rule;

import com.ratelimiter.model.RateLimitRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementation of RuleManager that stores rules in memory.
 * Rules are stored in a ConcurrentHashMap for thread-safe access and
 * maintained in a sorted list by priority for efficient matching.
 */
public class RuleManagerImpl implements RuleManager {

    private static final Logger logger = LoggerFactory.getLogger(RuleManagerImpl.class);

    private final ConcurrentHashMap<String, RateLimitRule> ruleMap = new ConcurrentHashMap<>();
    private volatile List<RateLimitRule> sortedRules = new ArrayList<>();

    @Override
    public void loadRules() {
        logger.info("Loading rate limit rules");
        rebuildSortedRules();
        logger.info("Loaded {} rules", sortedRules.size());
    }

    @Override
    public void addRule(RateLimitRule rule) {
        if (rule == null) {
            throw new IllegalArgumentException("Rule cannot be null");
        }
        if (rule.getRuleId() == null || rule.getRuleId().isEmpty()) {
            throw new IllegalArgumentException("Rule ID cannot be null or empty");
        }

        ruleMap.put(rule.getRuleId(), rule);
        rebuildSortedRules();
        logger.debug("Added rule: {}", rule.getRuleId());
    }

    @Override
    public void updateRule(RateLimitRule rule) {
        if (rule == null) {
            throw new IllegalArgumentException("Rule cannot be null");
        }
        if (rule.getRuleId() == null || rule.getRuleId().isEmpty()) {
            throw new IllegalArgumentException("Rule ID cannot be null or empty");
        }

        if (!ruleMap.containsKey(rule.getRuleId())) {
            throw new IllegalArgumentException("Rule not found: " + rule.getRuleId());
        }

        ruleMap.put(rule.getRuleId(), rule);
        rebuildSortedRules();
        logger.debug("Updated rule: {}", rule.getRuleId());
    }

    @Override
    public void removeRule(String ruleId) {
        if (ruleId == null || ruleId.isEmpty()) {
            throw new IllegalArgumentException("Rule ID cannot be null or empty");
        }

        RateLimitRule removed = ruleMap.remove(ruleId);
        if (removed != null) {
            rebuildSortedRules();
            logger.debug("Removed rule: {}", ruleId);
        }
    }

    @Override
    public RateLimitRule getRule(String ruleId) {
        if (ruleId == null || ruleId.isEmpty()) {
            return null;
        }
        return ruleMap.get(ruleId);
    }

    @Override
    public List<RateLimitRule> getAllRules() {
        return new ArrayList<>(sortedRules);
    }

    @Override
    public List<RateLimitRule> matchRules(RateLimitRequest request) {
        if (request == null) {
            return Collections.emptyList();
        }

        List<RateLimitRule> matchingRules = new ArrayList<>();
        for (RateLimitRule rule : sortedRules) {
            if (rule.isEnabled() && matchesRule(rule, request) && matchesCondition(rule, request)) {
                matchingRules.add(rule);
            }
        }
        return matchingRules;
    }

    /**
     * Check if a rule matches the request based on all its dimensions.
     *
     * @param rule the rule to check
     * @param request the request to match against
     * @return true if all dimensions match
     */
    private boolean matchesRule(RateLimitRule rule, RateLimitRequest request) {
        List<Dimension> dimensions = rule.getDimensions();
        if (dimensions == null || dimensions.isEmpty()) {
            return true;
        }

        for (Dimension dimension : dimensions) {
            if (!matchesDimension(dimension, request)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Check if a dimension matches the request.
     *
     * @param dimension the dimension to check
     * @param request the request to match against
     * @return true if the dimension matches
     */
    private boolean matchesDimension(Dimension dimension, RateLimitRequest request) {
        if (dimension == null || dimension.getType() == null) {
            return true;
        }

        switch (dimension.getType()) {
            case GLOBAL:
                return true;

            case API:
                return matchesApiPattern(dimension.getPattern(), request.getApiPath());

            case USER:
                return request.getUserId() != null;

            case IP:
                return request.getIp() != null;

            case HEADER:
                String headerName = dimension.getHeaderName();
                if (headerName == null || headerName.isEmpty()) {
                    return false;
                }
                return request.getHeaders().containsKey(headerName);

            case PARAM:
                String paramName = dimension.getParamName();
                if (paramName == null || paramName.isEmpty()) {
                    return false;
                }
                return request.getParams().containsKey(paramName);

            case USER_GROUP:
                String group = dimension.getGroup();
                if (group != null && !group.isEmpty()) {
                    return group.equals(request.getUserGroup());
                }
                return request.getUserGroup() != null;

            default:
                return false;
        }
    }

    /**
     * Match API path against a pattern.
     * Supports exact match and wildcard matching with "/**".
     *
     * @param pattern the pattern to match
     * @param apiPath the API path to check
     * @return true if the path matches the pattern
     */
    private boolean matchesApiPattern(String pattern, String apiPath) {
        if (pattern == null || pattern.isEmpty()) {
            return true;
        }
        if (apiPath == null) {
            return false;
        }

        // Exact match
        if (pattern.equals(apiPath)) {
            return true;
        }

        // Wildcard match with /**
        if (pattern.endsWith("/**")) {
            String prefix = pattern.substring(0, pattern.length() - 3);
            return apiPath.startsWith(prefix);
        }

        return false;
    }

    /**
     * Check if a rule's condition matches the request.
     *
     * @param rule the rule to check
     * @param request the request to match against
     * @return true if the condition matches
     */
    private boolean matchesCondition(RateLimitRule rule, RateLimitRequest request) {
        Map<String, String> condition = rule.getCondition();
        if (condition == null || condition.isEmpty()) {
            return true;
        }

        // Check userGroup condition
        String userGroupCondition = condition.get("userGroup");
        if (userGroupCondition != null && !userGroupCondition.isEmpty()) {
            if (!userGroupCondition.equals(request.getUserGroup())) {
                return false;
            }
        }

        // Additional conditions can be added here

        return true;
    }

    /**
     * Rebuild the sorted list of rules.
     * Rules are sorted by priority in ascending order.
     */
    private void rebuildSortedRules() {
        List<RateLimitRule> rules = new ArrayList<>(ruleMap.values());
        rules.sort((r1, r2) -> Integer.compare(r1.getPriority(), r2.getPriority()));
        this.sortedRules = rules;
    }
}
