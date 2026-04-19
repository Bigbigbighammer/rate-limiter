package com.ratelimiter.benchmark;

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

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * Comprehensive performance benchmark for the rate limiter.
 * Tests QPS, latency percentiles, algorithm comparison, concurrency, and local vs Redis.
 *
 * Run: mvn test-compile exec:java -Dexec.mainClass=com.ratelimiter.benchmark.Benchmark
 */
public class Benchmark {

    private static final int WARMUP_ITERATIONS = 5000;
    private static final int MEASURE_ITERATIONS = 100000;
    private static final int[] CONCURRENT_THREADS = {1, 4, 8, 16, 32};
    private static final int CONCURRENT_REQUESTS_PER_THREAD = 10000;
    private static final int REDIS_TIMEOUT_MS = 2000;

    private static RedisExecutor redisExecutor;
    private static LuaScriptManager scriptManager;

    public static void main(String[] args) throws Exception {
        boolean redisAvailable = initRedis();

        printHeader("Rate Limiter Performance Benchmark");
        printf("Iterations per test: %,d (warmup: %,d)%n", MEASURE_ITERATIONS, WARMUP_ITERATIONS);
        printf("Available processors: %d%n", Runtime.getRuntime().availableProcessors());
        printf("Redis available: %b%n%n", redisAvailable);

        // 1. Single-thread QPS per algorithm
        if (redisAvailable) {
            benchmarkAlgorithmQPS();
        }

        // 2. Latency percentiles per algorithm
        if (redisAvailable) {
            benchmarkLatency();
        }

        // 3. Concurrent throughput
        if (redisAvailable) {
            benchmarkConcurrency();
        }

        // 4. Local vs Redis comparison
        if (redisAvailable) {
            benchmarkLocalVsRedis();
        }

        // 5. Rule matching performance
        benchmarkRuleMatching();

        // 6. Full pipeline end-to-end
        if (redisAvailable) {
            benchmarkFullPipeline();
        }

        cleanup();
        printf("%n=== Benchmark Complete ===%n");
    }

    // ==================== Algorithm QPS ====================

    private static void benchmarkAlgorithmQPS() {
        printSection("1. Single-Thread QPS by Algorithm");

        for (Algorithm algo : Arrays.asList(Algorithm.TOKEN_BUCKET, Algorithm.FIXED_WINDOW, Algorithm.SLIDING_WINDOW)) {
            RateLimitRule rule = createRule(algo, 1000000, 60000);
            String key = "bench:" + algo.name().toLowerCase() + ":" + System.nanoTime();

            // Warmup
            for (int i = 0; i < WARMUP_ITERATIONS; i++) {
                redisExecutor.executeRateLimit(rule, key, 1);
            }

            // Measure
            long start = System.nanoTime();
            for (int i = 0; i < MEASURE_ITERATIONS; i++) {
                redisExecutor.executeRateLimit(rule, key, 1);
            }
            long elapsed = System.nanoTime() - start;

            double qps = MEASURE_ITERATIONS / (elapsed / 1_000_000_000.0);
            double avgUs = (elapsed / 1000.0) / MEASURE_ITERATIONS;
            printf("  %-20s QPS: %,12.0f   Avg latency: %8.1f µs%n", algo.name(), qps, avgUs);
        }
        printf("%n");
    }

    // ==================== Latency Percentiles ====================

    private static void benchmarkLatency() {
        printSection("2. Latency Distribution (µs)");

        for (Algorithm algo : Arrays.asList(Algorithm.TOKEN_BUCKET, Algorithm.FIXED_WINDOW, Algorithm.SLIDING_WINDOW)) {
            RateLimitRule rule = createRule(algo, 1000000, 60000);
            String key = "bench:lat:" + algo.name().toLowerCase() + ":" + System.nanoTime();

            // Warmup
            for (int i = 0; i < WARMUP_ITERATIONS; i++) {
                redisExecutor.executeRateLimit(rule, key, 1);
            }

            // Collect latencies
            long[] latencies = new long[MEASURE_ITERATIONS];
            for (int i = 0; i < MEASURE_ITERATIONS; i++) {
                long start = System.nanoTime();
                redisExecutor.executeRateLimit(rule, key, 1);
                latencies[i] = System.nanoTime() - start;
            }

            Arrays.sort(latencies);
            printf("  %-18s  p50: %7.1f  p90: %7.1f  p95: %7.1f  p99: %7.1f  max: %7.1f µs%n",
                    algo.name(),
                    us(latencies, 0.50),
                    us(latencies, 0.90),
                    us(latencies, 0.95),
                    us(latencies, 0.99),
                    us(latencies, 1.00));
        }
        printf("%n");
    }

    // ==================== Concurrent Throughput ====================

    private static void benchmarkConcurrency() {
        printSection("3. Concurrent Throughput (Fixed Window)");

        for (int threadCount : CONCURRENT_THREADS) {
            RateLimitRule rule = createRule(Algorithm.FIXED_WINDOW, 10_000_000, 60000);
            String key = "bench:conc:" + threadCount + ":" + System.nanoTime();

            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            LongAdder totalOps = new LongAdder();
            LongAdder totalTime = new LongAdder();
            CountDownLatch latch = new CountDownLatch(threadCount);

            long wallStart = System.nanoTime();

            for (int t = 0; t < threadCount; t++) {
                final String threadKey = key + ":t" + t;
                executor.submit(() -> {
                    try {
                        long threadStart = System.nanoTime();
                        for (int i = 0; i < CONCURRENT_REQUESTS_PER_THREAD; i++) {
                            redisExecutor.executeRateLimit(rule, threadKey, 1);
                            totalOps.increment();
                        }
                        totalTime.add(System.nanoTime() - threadStart);
                    } finally {
                        latch.countDown();
                    }
                });
            }

            try {
                latch.await(60, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            long wallElapsed = System.nanoTime() - wallStart;
            executor.shutdown();

            long totalRequests = (long) threadCount * CONCURRENT_REQUESTS_PER_THREAD;
            double qps = totalRequests / (wallElapsed / 1_000_000_000.0);
            double avgUs = (totalTime.sum() / 1000.0) / totalRequests;

            printf("  %2d threads  |  Total: %,10d req  |  QPS: %,10.0f  |  Avg: %7.1f µs%n",
                    threadCount, totalRequests, qps, avgUs);
        }
        printf("%n");
    }

    // ==================== Local vs Redis ====================

    private static void benchmarkLocalVsRedis() {
        printSection("4. Local Fallback vs Redis");

        // Redis
        RateLimitRule rule = createRule(Algorithm.FIXED_WINDOW, 1000000, 60000);
        String redisKey = "bench:vs:" + System.nanoTime();

        for (int i = 0; i < WARMUP_ITERATIONS; i++) {
            redisExecutor.executeRateLimit(rule, redisKey, 1);
        }

        long start = System.nanoTime();
        for (int i = 0; i < MEASURE_ITERATIONS; i++) {
            redisExecutor.executeRateLimit(rule, redisKey, 1);
        }
        long redisElapsed = System.nanoTime() - start;
        double redisQps = MEASURE_ITERATIONS / (redisElapsed / 1_000_000_000.0);

        // Local fallback
        FallbackManager fallbackManager = new FallbackManager(new FallbackConfig());
        RateLimitRequest request = RateLimitRequest.builder()
                .userId("bench-user").apiPath("/bench").tokens(1).build();

        for (int i = 0; i < WARMUP_ITERATIONS; i++) {
            fallbackManager.executeWithFallback(rule, request, () -> {
                throw new UnsupportedOperationException();
            });
        }

        start = System.nanoTime();
        for (int i = 0; i < MEASURE_ITERATIONS; i++) {
            fallbackManager.executeWithFallback(rule, request, () -> {
                throw new UnsupportedOperationException();
            });
        }
        long localElapsed = System.nanoTime() - start;
        double localQps = MEASURE_ITERATIONS / (localElapsed / 1_000_000_000.0);

        printf("  %-15s QPS: %,12.0f   Avg: %8.1f µs%n", "Redis", redisQps, (redisElapsed / 1000.0) / MEASURE_ITERATIONS);
        printf("  %-15s QPS: %,12.0f   Avg: %8.1f µs%n", "Local Fallback", localQps, (localElapsed / 1000.0) / MEASURE_ITERATIONS);
        printf("  Speedup: %.1fx faster with local fallback%n%n", localQps / redisQps);
    }

    // ==================== Rule Matching ====================

    private static void benchmarkRuleMatching() {
        printSection("5. Rule Matching Performance");

        RuleManagerImpl ruleManager = new RuleManagerImpl();
        for (int i = 0; i < 100; i++) {
            ruleManager.addRule(RateLimitRule.builder()
                    .ruleId("rule-" + i)
                    .name("Rule " + i)
                    .algorithm(Algorithm.FIXED_WINDOW)
                    .limit(1000)
                    .windowSize(60000)
                    .priority(i)
                    .enabled(true)
                    .addDimension(new Dimension(DimensionType.API))
                    .build());
        }
        ruleManager.loadRules();

        RateLimitRequest request = RateLimitRequest.builder()
                .userId("user-1").apiPath("/api/v1/test").build();

        // Warmup
        for (int i = 0; i < WARMUP_ITERATIONS; i++) {
            ruleManager.matchRules(request);
        }

        long start = System.nanoTime();
        for (int i = 0; i < MEASURE_ITERATIONS; i++) {
            ruleManager.matchRules(request);
        }
        long elapsed = System.nanoTime() - start;

        double qps = MEASURE_ITERATIONS / (elapsed / 1_000_000_000.0);
        double avgUs = (elapsed / 1000.0) / MEASURE_ITERATIONS;

        printf("  100 rules, API dimension match:%n");
        printf("  Match QPS: %,12.0f   Avg latency: %8.1f µs%n%n", qps, avgUs);
    }

    // ==================== Full Pipeline ====================

    private static void benchmarkFullPipeline() {
        printSection("6. Full Pipeline (Rule Match + Redis Execute + Response Build)");

        RuleManagerImpl ruleManager = new RuleManagerImpl();
        ruleManager.addRule(createRule(Algorithm.FIXED_WINDOW, 1000000, 60000));
        ruleManager.loadRules();

        FallbackManager fallbackManager = new FallbackManager(new FallbackConfig());
        ResponseBuilder responseBuilder = new ResponseBuilder();

        RateLimiterImpl limiter = new RateLimiterImpl(
                ruleManager, redisExecutor, fallbackManager, responseBuilder, MatchStrategy.ALL);

        RateLimitRequest request = RateLimitRequest.builder()
                .userId("bench-user").apiPath("/api/test").tokens(1).build();

        // Warmup
        for (int i = 0; i < WARMUP_ITERATIONS; i++) {
            limiter.check(request);
        }

        // Measure QPS
        long start = System.nanoTime();
        for (int i = 0; i < MEASURE_ITERATIONS; i++) {
            limiter.check(request);
        }
        long elapsed = System.nanoTime() - start;
        double qps = MEASURE_ITERATIONS / (elapsed / 1_000_000_000.0);

        // Measure latency distribution
        long[] latencies = new long[MEASURE_ITERATIONS];
        for (int i = 0; i < MEASURE_ITERATIONS; i++) {
            long s = System.nanoTime();
            limiter.check(request);
            latencies[i] = System.nanoTime() - s;
        }
        Arrays.sort(latencies);

        printf("  Full pipeline QPS: %,12.0f%n", qps);
        printf("  Latency:  p50: %7.1f  p90: %7.1f  p99: %7.1f µs%n",
                us(latencies, 0.50), us(latencies, 0.90), us(latencies, 0.99));

        limiter.shutdown(false);
        printf("%n");
    }

    // ==================== Helpers ====================

    private static boolean initRedis() {
        try {
            scriptManager = new LuaScriptManager(script -> "placeholder");
            redisExecutor = new RedisExecutor("localhost", 6379, "", REDIS_TIMEOUT_MS, scriptManager);

            scriptManager = new LuaScriptManager(script ->
                    redisExecutor.getConnection().sync().scriptLoad(script));

            redisExecutor = new RedisExecutor("localhost", 6379, "", REDIS_TIMEOUT_MS, scriptManager);
            redisExecutor.init();
            return redisExecutor.isAvailable();
        } catch (Exception e) {
            return false;
        }
    }

    private static void cleanup() {
        if (redisExecutor != null) {
            try {
                redisExecutor.getConnection().sync().keys("rate_limit:*").forEach(key -> {
                    redisExecutor.getConnection().sync().del(key);
                });
            } catch (Exception ignored) {}
            redisExecutor.shutdown();
        }
    }

    private static RateLimitRule createRule(Algorithm algo, long limit, long windowSize) {
        return RateLimitRule.builder()
                .ruleId("bench-rule-" + algo.name())
                .name("Benchmark " + algo.name())
                .algorithm(algo)
                .limit(limit)
                .windowSize(windowSize)
                .refillRate(algo == Algorithm.TOKEN_BUCKET ? 1000L : null)
                .enabled(true)
                .addDimension(new Dimension(DimensionType.GLOBAL))
                .build();
    }

    private static double us(long[] sortedLatencies, double percentile) {
        int index = (int) Math.ceil(percentile * sortedLatencies.length) - 1;
        return sortedLatencies[Math.max(0, index)] / 1000.0;
    }

    private static void printHeader(String title) {
        printf("%n%s%n", "=".repeat(70));
        printf("  %s%n", title);
        printf("%s%n%n", "=".repeat(70));
    }

    private static void printSection(String title) {
        printf("--- %s ---%n", title);
    }

    private static void printf(String fmt, Object... args) {
        System.out.printf(fmt, args);
    }
}
