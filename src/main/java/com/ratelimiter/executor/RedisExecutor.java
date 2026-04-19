package com.ratelimiter.executor;

import com.ratelimiter.rule.Algorithm;
import com.ratelimiter.rule.RateLimitRule;
import com.ratelimiter.util.KeyBuilder;
import com.ratelimiter.util.TimeUtils;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisConnectionException;
import io.lettuce.core.RedisException;
import io.lettuce.core.RedisURI;
import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Executes rate limiting Lua scripts in Redis.
 * Handles Redis connection management, script execution, and result parsing.
 */
public class RedisExecutor {

    private static final Logger logger = LoggerFactory.getLogger(RedisExecutor.class);

    private final RedisClient redisClient;
    private final LuaScriptManager scriptManager;
    private volatile StatefulRedisConnection<String, String> connection;

    /**
     * Creates a new RedisExecutor with the specified configuration.
     *
     * @param host          the Redis host
     * @param port          the Redis port
     * @param password      the Redis password (empty string for no auth)
     * @param timeoutMs     the connection timeout in milliseconds
     * @param scriptManager the Lua script manager
     */
    public RedisExecutor(String host, int port, String password, int timeoutMs,
                         LuaScriptManager scriptManager) {
        Objects.requireNonNull(scriptManager, "scriptManager must not be null");

        RedisURI.Builder uriBuilder = RedisURI.builder()
                .withHost(host != null ? host : "localhost")
                .withPort(port > 0 ? port : 6379)
                .withTimeout(Duration.ofMillis(timeoutMs > 0 ? timeoutMs : 50));

        if (password != null && !password.isEmpty()) {
            uriBuilder.withPassword(password.toCharArray());
        }

        this.redisClient = RedisClient.create(uriBuilder.build());
        this.scriptManager = scriptManager;
    }

    /**
     * Initializes the Redis connection and loads Lua scripts.
     *
     * @throws RedisConnectionException if unable to connect to Redis
     */
    public void init() {
        try {
            connection = redisClient.connect();
            scriptManager.loadAllScripts();
            logger.info("RedisExecutor initialized and scripts loaded");
        } catch (RedisConnectionException e) {
            logger.error("Failed to connect to Redis", e);
            throw e;
        }
    }

    /**
     * Executes a rate limiting script for the given rule and key.
     *
     * @param rule          the rate limit rule
     * @param key           the Redis key for the rate limit
     * @param requestTokens the number of tokens requested
     * @return a long array: [allowed (1/0), remaining]
     * @throws RedisException if the script execution fails
     */
    @SuppressWarnings("unchecked")
    public long[] executeRateLimit(RateLimitRule rule, String key, int requestTokens) {
        ensureConnection();
        RedisCommands<String, String> commands = connection.sync();
        Algorithm algorithm = rule.getAlgorithm();

        try {
            return executeByAlgorithm(commands, algorithm, rule, key, requestTokens);
        } catch (RedisException e) {
            if (isNoScriptError(e)) {
                logger.warn("Script not found in Redis cache, reloading");
                LuaScript script = LuaScript.fromAlgorithm(algorithm);
                scriptManager.reloadScript(script);
                return executeByAlgorithm(commands, algorithm, rule, key, requestTokens);
            }
            throw e;
        }
    }

    /**
     * Checks if Redis is reachable.
     *
     * @return true if Redis is available
     */
    public boolean isAvailable() {
        if (connection == null || !connection.isOpen()) {
            return false;
        }
        try {
            connection.sync().ping();
            return true;
        } catch (Exception e) {
            logger.debug("Redis health check failed", e);
            return false;
        }
    }

    /**
     * Gets the current connection, reconnecting if necessary.
     *
     * @return the active Redis connection
     */
    public StatefulRedisConnection<String, String> getConnection() {
        ensureConnection();
        return connection;
    }

    /**
     * Closes the Redis connection and releases resources.
     */
    public void shutdown() {
        try {
            if (connection != null && connection.isOpen()) {
                connection.close();
            }
        } catch (Exception e) {
            logger.warn("Error closing Redis connection", e);
        }
        try {
            redisClient.shutdown();
        } catch (Exception e) {
            logger.warn("Error shutting down Redis client", e);
        }
        logger.info("RedisExecutor shut down");
    }

    /**
     * Executes the rate limit script based on the algorithm type.
     */
    private long[] executeByAlgorithm(RedisCommands<String, String> commands,
                                       Algorithm algorithm, RateLimitRule rule,
                                       String key, int requestTokens) {
        switch (algorithm) {
            case TOKEN_BUCKET:
                return executeTokenBucket(commands, rule, key, requestTokens);
            case SLIDING_WINDOW:
                return executeSlidingWindow(commands, rule, key);
            case FIXED_WINDOW:
                return executeFixedWindow(commands, rule, key);
            default:
                throw new IllegalArgumentException("Unsupported algorithm: " + algorithm);
        }
    }

    /**
     * Converts Lettuce MULTI output to a long array.
     * Lettuce returns ArrayList<String> for MULTI scripts.
     */
    @SuppressWarnings("unchecked")
    private long[] toLongArray(Object result) {
        if (result instanceof long[]) {
            return (long[]) result;
        }
        if (result instanceof List) {
            List<?> list = (List<?>) result;
            long[] arr = new long[list.size()];
            for (int i = 0; i < list.size(); i++) {
                Object val = list.get(i);
                if (val instanceof Number) {
                    arr[i] = ((Number) val).longValue();
                } else {
                    arr[i] = Long.parseLong(val.toString());
                }
            }
            return arr;
        }
        throw new RedisException("Unexpected script result type: " + result.getClass());
    }

    /**
     * Executes token bucket algorithm.
     * KEYS[1]: rate limit key
     * ARGV: capacity, refill_rate, current_time, requested_tokens
     */
    private long[] executeTokenBucket(RedisCommands<String, String> commands,
                                       RateLimitRule rule, String key, int requestTokens) {
        String sha = getSha(Algorithm.TOKEN_BUCKET);
        long now = TimeUtils.currentTimeMillis();
        long refillRate = rule.getRefillRate() != null ? rule.getRefillRate() : rule.getLimit();

        String[] keys = {key};
        String[] args = {
                String.valueOf(rule.getLimit()),
                String.valueOf(refillRate),
                String.valueOf(now),
                String.valueOf(requestTokens)
        };

        Object result = commands.evalsha(sha, ScriptOutputType.MULTI, keys, args);
        return toLongArray(result);
    }

    /**
     * Executes sliding window algorithm.
     * KEYS[1]: current window key, KEYS[2]: previous window key
     * ARGV: window_size, current_time, limit
     */
    private long[] executeSlidingWindow(RedisCommands<String, String> commands,
                                         RateLimitRule rule, String key) {
        String sha = getSha(Algorithm.SLIDING_WINDOW);
        long now = TimeUtils.currentTimeMillis();
        long windowSize = rule.getWindowSize();

        String currentKey = KeyBuilder.buildFixedWindowKey(key, windowSize, now);
        String previousKey = KeyBuilder.buildSlidingWindowPreviousKey(key, windowSize, now);

        String[] keys = {currentKey, previousKey};
        String[] args = {
                String.valueOf(windowSize),
                String.valueOf(now),
                String.valueOf(rule.getLimit())
        };

        Object result = commands.evalsha(sha, ScriptOutputType.MULTI, keys, args);
        return toLongArray(result);
    }

    /**
     * Executes fixed window algorithm.
     * KEYS[1]: rate limit key
     * ARGV: window_size, current_time, limit
     */
    private long[] executeFixedWindow(RedisCommands<String, String> commands,
                                       RateLimitRule rule, String key) {
        String sha = getSha(Algorithm.FIXED_WINDOW);
        long now = TimeUtils.currentTimeMillis();
        long windowSize = rule.getWindowSize();

        String[] keys = {key};
        String[] args = {
                String.valueOf(windowSize),
                String.valueOf(now),
                String.valueOf(rule.getLimit())
        };

        Object result = commands.evalsha(sha, ScriptOutputType.MULTI, keys, args);
        return toLongArray(result);
    }

    /**
     * Gets the SHA for a given algorithm from the script manager.
     */
    private String getSha(Algorithm algorithm) {
        String sha = scriptManager.getSha(algorithm);
        if (sha == null) {
            throw new IllegalStateException("Script not loaded for algorithm: " + algorithm);
        }
        return sha;
    }

    /**
     * Ensures a connection is established, reconnecting if needed.
     */
    private void ensureConnection() {
        if (connection == null || !connection.isOpen()) {
            synchronized (this) {
                if (connection == null || !connection.isOpen()) {
                    try {
                        if (connection != null) {
                            try { connection.close(); } catch (Exception ignored) { }
                        }
                        connection = redisClient.connect();
                        logger.info("Reconnected to Redis");
                    } catch (RedisConnectionException e) {
                        throw new RedisException("Unable to connect to Redis", e);
                    }
                }
            }
        }
    }

    /**
     * Checks if the exception indicates a missing script in Redis.
     */
    private boolean isNoScriptError(RedisException e) {
        return e.getMessage() != null && e.getMessage().contains("NOSCRIPT");
    }
}
