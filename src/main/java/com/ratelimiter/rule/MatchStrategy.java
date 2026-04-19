package com.ratelimiter.rule;

/**
 * Enum representing how to handle multiple matching rules.
 */
public enum MatchStrategy {
    /**
     * Apply all matching rules.
     */
    ALL,

    /**
     * Apply only the strictest matching rule.
     */
    STRICT,

    /**
     * Apply the first matching rule.
     */
    FIRST
}
