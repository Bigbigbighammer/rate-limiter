package com.ratelimiter.rule;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for RateLimitRule class.
 */
class RateLimitRuleTest {

    @Test
    void testRuleBuilder() {
        // Setup dimensions
        List<Dimension> dimensions = new ArrayList<>();
        Dimension apiDimension = new Dimension(DimensionType.API);
        apiDimension.setPattern("/api/**");
        dimensions.add(apiDimension);

        Dimension userDimension = new Dimension(DimensionType.USER);
        dimensions.add(userDimension);

        // Setup condition
        Map<String, String> condition = new HashMap<>();
        condition.put("role", "premium");

        // Build rule using builder pattern
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("rule-001")
                .name("API Rate Limit")
                .priority(10)
                .dimensions(dimensions)
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .refillRate(10L)
                .condition(condition)
                .enabled(true)
                .build();

        // Verify all fields are set correctly
        assertEquals("rule-001", rule.getRuleId());
        assertEquals("API Rate Limit", rule.getName());
        assertEquals(10, rule.getPriority());
        assertEquals(2, rule.getDimensions().size());
        assertEquals(DimensionType.API, rule.getDimensions().get(0).getType());
        assertEquals("/api/**", rule.getDimensions().get(0).getPattern());
        assertEquals(DimensionType.USER, rule.getDimensions().get(1).getType());
        assertEquals(Algorithm.TOKEN_BUCKET, rule.getAlgorithm());
        assertEquals(100, rule.getLimit());
        assertEquals(60000, rule.getWindowSize());
        assertEquals(10L, rule.getRefillRate());
        assertEquals(1, rule.getCondition().size());
        assertEquals("premium", rule.getCondition().get("role"));
        assertTrue(rule.isEnabled());
    }

    @Test
    void testRuleDefaultValues() {
        // Create rule with default constructor
        RateLimitRule rule = new RateLimitRule();

        // Verify default values
        assertEquals(0, rule.getPriority(), "Priority should default to 0");
        assertFalse(rule.isEnabled(), "Enabled should default to false");
        assertNotNull(rule.getDimensions(), "Dimensions should not be null");
        assertTrue(rule.getDimensions().isEmpty(), "Dimensions should be empty by default");
    }

    @Test
    void testRuleBuilderDefaultValues() {
        // Build rule with minimal fields
        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("rule-002")
                .algorithm(Algorithm.FIXED_WINDOW)
                .limit(50)
                .windowSize(1000)
                .build();

        // Verify default values from builder
        assertEquals(0, rule.getPriority(), "Priority should default to 0");
        assertFalse(rule.isEnabled(), "Enabled should default to false");
        assertNotNull(rule.getDimensions(), "Dimensions should not be null");
        assertTrue(rule.getDimensions().isEmpty(), "Dimensions should be empty by default");
        assertNull(rule.getRefillRate(), "RefillRate should be null by default");
        assertNull(rule.getCondition(), "Condition should be null by default");
    }

    @Test
    void testAddDimension() {
        Dimension dimension = new Dimension(DimensionType.IP);

        RateLimitRule rule = RateLimitRule.builder()
                .ruleId("rule-003")
                .algorithm(Algorithm.SLIDING_WINDOW)
                .limit(1000)
                .windowSize(60000)
                .addDimension(dimension)
                .build();

        assertEquals(1, rule.getDimensions().size());
        assertEquals(DimensionType.IP, rule.getDimensions().get(0).getType());
    }

    @Test
    void testSettersAndGetters() {
        RateLimitRule rule = new RateLimitRule();

        rule.setRuleId("rule-004");
        rule.setName("Test Rule");
        rule.setPriority(5);
        rule.setAlgorithm(Algorithm.LEAKY_BUCKET);
        rule.setLimit(500);
        rule.setWindowSize(30000);
        rule.setRefillRate(20L);
        rule.setEnabled(true);

        assertEquals("rule-004", rule.getRuleId());
        assertEquals("Test Rule", rule.getName());
        assertEquals(5, rule.getPriority());
        assertEquals(Algorithm.LEAKY_BUCKET, rule.getAlgorithm());
        assertEquals(500, rule.getLimit());
        assertEquals(30000, rule.getWindowSize());
        assertEquals(20L, rule.getRefillRate());
        assertTrue(rule.isEnabled());
    }

    @Test
    void testDimensionEqualsAndHashCode() {
        Dimension dim1 = new Dimension(DimensionType.API);
        dim1.setPattern("/api/**");

        Dimension dim2 = new Dimension(DimensionType.API);
        dim2.setPattern("/api/**");

        Dimension dim3 = new Dimension(DimensionType.USER);

        assertEquals(dim1, dim2);
        assertEquals(dim1.hashCode(), dim2.hashCode());
        assertNotEquals(dim1, dim3);
    }

    @Test
    void testRuleEqualsAndHashCode() {
        List<Dimension> dimensions = new ArrayList<>();
        dimensions.add(new Dimension(DimensionType.USER));

        RateLimitRule rule1 = RateLimitRule.builder()
                .ruleId("rule-001")
                .name("Test")
                .priority(5)
                .dimensions(dimensions)
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        RateLimitRule rule2 = RateLimitRule.builder()
                .ruleId("rule-001")
                .name("Test")
                .priority(5)
                .dimensions(dimensions)
                .algorithm(Algorithm.TOKEN_BUCKET)
                .limit(100)
                .windowSize(60000)
                .enabled(true)
                .build();

        RateLimitRule rule3 = RateLimitRule.builder()
                .ruleId("rule-002")
                .name("Different")
                .build();

        assertEquals(rule1, rule2);
        assertEquals(rule1.hashCode(), rule2.hashCode());
        assertNotEquals(rule1, rule3);
    }
}
