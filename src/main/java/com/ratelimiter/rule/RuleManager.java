package com.ratelimiter.rule;

import com.ratelimiter.model.RateLimitRequest;

import java.util.List;

/**
 * Interface for managing rate limiting rules.
 * Provides methods to load, add, update, remove, and match rules.
 */
public interface RuleManager {

    /**
     * Load rules from configuration or storage.
     */
    void loadRules();

    /**
     * Add a new rate limit rule.
     *
     * @param rule the rule to add
     */
    void addRule(RateLimitRule rule);

    /**
     * Update an existing rate limit rule.
     *
     * @param rule the rule to update
     */
    void updateRule(RateLimitRule rule);

    /**
     * Remove a rule by its ID.
     *
     * @param ruleId the ID of the rule to remove
     */
    void removeRule(String ruleId);

    /**
     * Get a rule by its ID.
     *
     * @param ruleId the ID of the rule
     * @return the rule, or null if not found
     */
    RateLimitRule getRule(String ruleId);

    /**
     * Get all rules sorted by priority.
     *
     * @return list of all rules
     */
    List<RateLimitRule> getAllRules();

    /**
     * Find all rules that match the given request.
     *
     * @param request the rate limit request
     * @return list of matching rules sorted by priority
     */
    List<RateLimitRule> matchRules(RateLimitRequest request);
}
