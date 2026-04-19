package com.ratelimiter.rule;

import com.ratelimiter.model.RateLimitRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for RuleManagerImpl class.
 */
class RuleManagerTest {

    private RuleManager ruleManager;

    @BeforeEach
    void setUp() {
        ruleManager = new RuleManagerImpl();
    }

    @Test
    void testMatchRules_matchAll() {
        // Create a global rule (priority 0)
        RateLimitRule globalRule = RateLimitRule.builder()
                .ruleId("global-rule")
                .name("Global Rate Limit")
                .priority(0)
                .addDimension(new Dimension(DimensionType.GLOBAL))
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(1000)
                .windowSize(60000)
                .enabled(true)
                .build();

        // Create an API rule (priority 10)
        Dimension apiDimension = new Dimension(DimensionType.API);
        apiDimension.setPattern("/api/**");

        RateLimitRule apiRule = RateLimitRule.builder()
                .ruleId("api-rule")
                .name("API Rate Limit")
                .priority(10)
                .addDimension(apiDimension)
                .addDimension(new Dimension(DimensionType.USER))
                .algorithm(Algorithm.SLIDING_WINDOW)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        ruleManager.addRule(globalRule);
        ruleManager.addRule(apiRule);

        // Create a request that matches both rules
        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user123")
                .apiPath("/api/users")
                .build();

        List<RateLimitRule> matchingRules = ruleManager.matchRules(request);

        assertEquals(2, matchingRules.size());
        // Rules should be sorted by priority (ascending)
        assertEquals("global-rule", matchingRules.get(0).getRuleId());
        assertEquals("api-rule", matchingRules.get(1).getRuleId());
    }

    @Test
    void testMatchRules_matchGlobalOnly() {
        // Create a global rule
        RateLimitRule globalRule = RateLimitRule.builder()
                .ruleId("global-rule")
                .name("Global Rate Limit")
                .priority(0)
                .addDimension(new Dimension(DimensionType.GLOBAL))
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(1000)
                .windowSize(60000)
                .enabled(true)
                .build();

        // Create an API rule that requires user
        Dimension apiDimension = new Dimension(DimensionType.API);
        apiDimension.setPattern("/api/**");

        RateLimitRule apiRule = RateLimitRule.builder()
                .ruleId("api-rule")
                .name("API Rate Limit")
                .priority(10)
                .addDimension(apiDimension)
                .addDimension(new Dimension(DimensionType.USER))
                .algorithm(Algorithm.SLIDING_WINDOW)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        ruleManager.addRule(globalRule);
        ruleManager.addRule(apiRule);

        // Create a request without userId (only matches global)
        RateLimitRequest request = RateLimitRequest.builder()
                .apiPath("/api/users")
                .build();

        List<RateLimitRule> matchingRules = ruleManager.matchRules(request);

        assertEquals(1, matchingRules.size());
        assertEquals("global-rule", matchingRules.get(0).getRuleId());
    }

    @Test
    void testAddRule() {
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("test-rule")
                .name("Test Rule")
                .priority(5)
                .addDimension(new Dimension(DimensionType.USER))
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        ruleManager.addRule(rule);

        // Verify the rule was added
        RateLimitRule retrieved = ruleManager.getRule("test-rule");
        assertNotNull(retrieved);
        assertEquals("test-rule", retrieved.getRuleId());
        assertEquals("Test Rule", retrieved.getName());

        // Verify it's in the list of all rules
        List<RateLimitRule> allRules = ruleManager.getAllRules();
        assertEquals(1, allRules.size());
    }

    @Test
    void testAddRule_nullRuleId() {
        RateLimitRule rule = new RateLimitRule();
        rule.setName("Test");

        assertThrows(IllegalArgumentException.class, () -> ruleManager.addRule(rule));
    }

    @Test
    void testAddRule_nullRule() {
        assertThrows(IllegalArgumentException.class, () -> ruleManager.addRule(null));
    }

    @Test
    void testRemoveRule() {
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("test-rule")
                .name("Test Rule")
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .build();

        ruleManager.addRule(rule);
        assertNotNull(ruleManager.getRule("test-rule"));

        ruleManager.removeRule("test-rule");

        assertNull(ruleManager.getRule("test-rule"));
        assertTrue(ruleManager.getAllRules().isEmpty());
    }

    @Test
    void testRemoveRule_nullRuleId() {
        assertThrows(IllegalArgumentException.class, () -> ruleManager.removeRule(null));
    }

    @Test
    void testRemoveRule_emptyRuleId() {
        assertThrows(IllegalArgumentException.class, () -> ruleManager.removeRule(""));
    }

    @Test
    void testUpdateRule() {
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("test-rule")
                .name("Original Name")
                .priority(5)
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(false)
                .build();

        ruleManager.addRule(rule);

        // Update the rule
        RateLimitRule updatedRule = RateLimitRule.builder()
                .ruleId("test-rule")
                .name("Updated Name")
                .priority(10)
                .algorithm(Algorithm.SLIDING_WINDOW)
                .limit(200)
                .windowSize(30000)
                .enabled(true)
                .build();

        ruleManager.updateRule(updatedRule);

        RateLimitRule retrieved = ruleManager.getRule("test-rule");
        assertNotNull(retrieved);
        assertEquals("Updated Name", retrieved.getName());
        assertEquals(10, retrieved.getPriority());
        assertEquals(Algorithm.SLIDING_WINDOW, retrieved.getAlgorithm());
        assertEquals(200, retrieved.getLimit());
        assertEquals(30000, retrieved.getWindowSize());
        assertTrue(retrieved.isEnabled());
    }

    @Test
    void testUpdateRule_notExists() {
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("nonexistent")
                .name("Test")
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .build();

        assertThrows(IllegalArgumentException.class, () -> ruleManager.updateRule(rule));
    }

    @Test
    void testUpdateRule_nullRuleId() {
        RateLimitRule rule = new RateLimitRule();
        rule.setName("Test");

        assertThrows(IllegalArgumentException.class, () -> ruleManager.updateRule(rule));
    }

    @Test
    void testDisabledRuleNotMatched() {
        // Create enabled rule
        RateLimitRule enabledRule = RateLimitRule.builder()
                .ruleId("enabled-rule")
                .name("Enabled Rule")
                .priority(0)
                .addDimension(new Dimension(DimensionType.GLOBAL))
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        // Create disabled rule
        RateLimitRule disabledRule = RateLimitRule.builder()
                .ruleId("disabled-rule")
                .name("Disabled Rule")
                .priority(10)
                .addDimension(new Dimension(DimensionType.GLOBAL))
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(50)
                .windowSize(60000)
                .enabled(false)
                .build();

        ruleManager.addRule(enabledRule);
        ruleManager.addRule(disabledRule);

        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user123")
                .build();

        List<RateLimitRule> matchingRules = ruleManager.matchRules(request);

        assertEquals(1, matchingRules.size());
        assertEquals("enabled-rule", matchingRules.get(0).getRuleId());
    }

    @Test
    void testGetRule_notExists() {
        assertNull(ruleManager.getRule("nonexistent"));
    }

    @Test
    void testGetRule_nullRuleId() {
        assertNull(ruleManager.getRule(null));
    }

    @Test
    void testGetAllRules_empty() {
        List<RateLimitRule> rules = ruleManager.getAllRules();
        assertNotNull(rules);
        assertTrue(rules.isEmpty());
    }

    @Test
    void testGetAllRules_returnsCopy() {
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("test-rule")
                .name("Test")
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .build();

        ruleManager.addRule(rule);

        List<RateLimitRule> rules1 = ruleManager.getAllRules();
        List<RateLimitRule> rules2 = ruleManager.getAllRules();

        // Verify that modifications to returned list don't affect internal state
        rules1.clear();
        assertEquals(1, rules2.size());
        assertEquals(1, ruleManager.getAllRules().size());
    }

    @Test
    void testLoadRules() {
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("test-rule")
                .name("Test")
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .build();

        ruleManager.addRule(rule);
        ruleManager.loadRules(); // Should rebuild sorted list

        assertNotNull(ruleManager.getRule("test-rule"));
    }

    @Test
    void testMatchRules_nullRequest() {
        List<RateLimitRule> matchingRules = ruleManager.matchRules(null);
        assertNotNull(matchingRules);
        assertTrue(matchingRules.isEmpty());
    }

    @Test
    void testMatchRules_withHeaderDimension() {
        Dimension headerDimension = new Dimension(DimensionType.HEADER);
        headerDimension.setHeaderName("X-API-Key");

        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("header-rule")
                .name("Header Rule")
                .addDimension(headerDimension)
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        ruleManager.addRule(rule);

        // Request with matching header
        Map<String, String> headers = new HashMap<>();
        headers.put("X-API-Key", "test-key");

        RateLimitRequest request1 = RateLimitRequest.builder()
                .headers(headers)
                .build();

        List<RateLimitRule> matchingRules1 = ruleManager.matchRules(request1);
        assertEquals(1, matchingRules1.size());

        // Request without matching header
        RateLimitRequest request2 = RateLimitRequest.builder()
                .build();

        List<RateLimitRule> matchingRules2 = ruleManager.matchRules(request2);
        assertTrue(matchingRules2.isEmpty());
    }

    @Test
    void testMatchRules_withParamDimension() {
        Dimension paramDimension = new Dimension(DimensionType.PARAM);
        paramDimension.setParamName("version");

        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("param-rule")
                .name("Param Rule")
                .addDimension(paramDimension)
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        ruleManager.addRule(rule);

        // Request with matching param
        Map<String, String> params = new HashMap<>();
        params.put("version", "v1");

        RateLimitRequest request1 = RateLimitRequest.builder()
                .params(params)
                .build();

        List<RateLimitRule> matchingRules1 = ruleManager.matchRules(request1);
        assertEquals(1, matchingRules1.size());

        // Request without matching param
        RateLimitRequest request2 = RateLimitRequest.builder()
                .build();

        List<RateLimitRule> matchingRules2 = ruleManager.matchRules(request2);
        assertTrue(matchingRules2.isEmpty());
    }

    @Test
    void testMatchRules_withUserGroupDimension() {
        // Rule with specific user group
        Dimension userGroupDimension = new Dimension(DimensionType.USER_GROUP);
        userGroupDimension.setGroup("premium");

        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("premium-rule")
                .name("Premium Rule")
                .addDimension(userGroupDimension)
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        ruleManager.addRule(rule);

        // Request with matching user group
        RateLimitRequest request1 = RateLimitRequest.builder()
                .userGroup("premium")
                .build();

        List<RateLimitRule> matchingRules1 = ruleManager.matchRules(request1);
        assertEquals(1, matchingRules1.size());

        // Request with different user group
        RateLimitRequest request2 = RateLimitRequest.builder()
                .userGroup("basic")
                .build();

        List<RateLimitRule> matchingRules2 = ruleManager.matchRules(request2);
        assertTrue(matchingRules2.isEmpty());

        // Request without user group
        RateLimitRequest request3 = RateLimitRequest.builder()
                .build();

        List<RateLimitRule> matchingRules3 = ruleManager.matchRules(request3);
        assertTrue(matchingRules3.isEmpty());
    }

    @Test
    void testMatchRules_withUserGroupDimensionNoGroup() {
        // Rule with user group dimension but no specific group set
        Dimension userGroupDimension = new Dimension(DimensionType.USER_GROUP);
        // group is null

        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("usergroup-rule")
                .name("UserGroup Rule")
                .addDimension(userGroupDimension)
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        ruleManager.addRule(rule);

        // Request with any user group
        RateLimitRequest request1 = RateLimitRequest.builder()
                .userGroup("premium")
                .build();

        List<RateLimitRule> matchingRules1 = ruleManager.matchRules(request1);
        assertEquals(1, matchingRules1.size());

        // Request without user group
        RateLimitRequest request2 = RateLimitRequest.builder()
                .build();

        List<RateLimitRule> matchingRules2 = ruleManager.matchRules(request2);
        assertTrue(matchingRules2.isEmpty());
    }

    @Test
    void testMatchRules_withCondition() {
        Map<String, String> condition = new HashMap<>();
        condition.put("userGroup", "vip");

        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("vip-rule")
                .name("VIP Rule")
                .addDimension(new Dimension(DimensionType.GLOBAL))
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .condition(condition)
                .enabled(true)
                .build();

        ruleManager.addRule(rule);

        // Request with matching condition
        RateLimitRequest request1 = RateLimitRequest.builder()
                .userGroup("vip")
                .build();

        List<RateLimitRule> matchingRules1 = ruleManager.matchRules(request1);
        assertEquals(1, matchingRules1.size());

        // Request with non-matching condition
        RateLimitRequest request2 = RateLimitRequest.builder()
                .userGroup("regular")
                .build();

        List<RateLimitRule> matchingRules2 = ruleManager.matchRules(request2);
        assertTrue(matchingRules2.isEmpty());
    }

    @Test
    void testMatchRules_withIpDimension() {
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("ip-rule")
                .name("IP Rule")
                .addDimension(new Dimension(DimensionType.IP))
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        ruleManager.addRule(rule);

        // Request with IP
        RateLimitRequest request1 = RateLimitRequest.builder()
                .ip("192.168.1.1")
                .build();

        List<RateLimitRule> matchingRules1 = ruleManager.matchRules(request1);
        assertEquals(1, matchingRules1.size());

        // Request without IP
        RateLimitRequest request2 = RateLimitRequest.builder()
                .build();

        List<RateLimitRule> matchingRules2 = ruleManager.matchRules(request2);
        assertTrue(matchingRules2.isEmpty());
    }

    @Test
    void testMatchRules_exactApiMatch() {
        Dimension apiDimension = new Dimension(DimensionType.API);
        apiDimension.setPattern("/api/users");

        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("exact-api-rule")
                .name("Exact API Rule")
                .addDimension(apiDimension)
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        ruleManager.addRule(rule);

        // Exact match
        RateLimitRequest request1 = RateLimitRequest.builder()
                .apiPath("/api/users")
                .build();
        assertEquals(1, ruleManager.matchRules(request1).size());

        // Different path
        RateLimitRequest request2 = RateLimitRequest.builder()
                .apiPath("/api/users/123")
                .build();
        assertTrue(ruleManager.matchRules(request2).isEmpty());
    }

    @Test
    void testMatchRules_wildcardApiMatch() {
        Dimension apiDimension = new Dimension(DimensionType.API);
        apiDimension.setPattern("/api/**");

        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("wildcard-api-rule")
                .name("Wildcard API Rule")
                .addDimension(apiDimension)
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        ruleManager.addRule(rule);

        // Match /api/users
        RateLimitRequest request1 = RateLimitRequest.builder()
                .apiPath("/api/users")
                .build();
        assertEquals(1, ruleManager.matchRules(request1).size());

        // Match /api/users/123
        RateLimitRequest request2 = RateLimitRequest.builder()
                .apiPath("/api/users/123")
                .build();
        assertEquals(1, ruleManager.matchRules(request2).size());

        // Not match /other
        RateLimitRequest request3 = RateLimitRequest.builder()
                .apiPath("/other")
                .build();
        assertTrue(ruleManager.matchRules(request3).isEmpty());
    }

    @Test
    void testRulesSortedByPriority() {
        RateLimitRule rule1 = RateLimitRule.builder()
                .ruleId("rule-1")
                .name("Rule 1")
                .priority(10)
                .addDimension(new Dimension(DimensionType.GLOBAL))
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        RateLimitRule rule2 = RateLimitRule.builder()
                .ruleId("rule-2")
                .name("Rule 2")
                .priority(0)
                .addDimension(new Dimension(DimensionType.GLOBAL))
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        RateLimitRule rule3 = RateLimitRule.builder()
                .ruleId("rule-3")
                .name("Rule 3")
                .priority(5)
                .addDimension(new Dimension(DimensionType.GLOBAL))
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        // Add rules in random order
        ruleManager.addRule(rule1);
        ruleManager.addRule(rule2);
        ruleManager.addRule(rule3);

        List<RateLimitRule> rules = ruleManager.getAllRules();

        // Should be sorted by priority (ascending)
        assertEquals(3, rules.size());
        assertEquals("rule-2", rules.get(0).getRuleId()); // priority 0
        assertEquals("rule-3", rules.get(1).getRuleId()); // priority 5
        assertEquals("rule-1", rules.get(2).getRuleId()); // priority 10
    }
}
