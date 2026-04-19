package com.ratelimiter.executor;

import com.ratelimiter.rule.Algorithm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages Lua script lifecycle in Redis.
 * Handles loading scripts into Redis, caching SHA digests, and reloading on script flush.
 */
public class LuaScriptManager {

    private static final Logger logger = LoggerFactory.getLogger(LuaScriptManager.class);

    private final ConcurrentHashMap<Algorithm, String> shaCache = new ConcurrentHashMap<>();
    private final RedisScriptExecutor scriptExecutor;

    /**
     * Functional interface for executing Redis SCRIPT LOAD command.
     */
    @FunctionalInterface
    public interface RedisScriptExecutor {
        /**
         * Loads a script into Redis and returns its SHA digest.
         *
         * @param scriptContent the Lua script content
         * @return the SHA digest of the loaded script
         */
        String scriptLoad(String scriptContent);
    }

    /**
     * Creates a new LuaScriptManager with the specified script executor.
     *
     * @param scriptExecutor the Redis script executor for loading scripts
     */
    public LuaScriptManager(RedisScriptExecutor scriptExecutor) {
        if (scriptExecutor == null) {
            throw new IllegalArgumentException("scriptExecutor must not be null");
        }
        this.scriptExecutor = scriptExecutor;
    }

    /**
     * Loads all Lua scripts into Redis and caches their SHA digests.
     */
    public void loadAllScripts() {
        logger.info("Loading all Lua scripts into Redis");
        for (LuaScript script : LuaScript.values()) {
            loadScript(script);
        }
        logger.info("Loaded {} Lua scripts", LuaScript.values().length);
    }

    /**
     * Loads a single Lua script into Redis.
     *
     * @param script the script to load
     * @return the SHA digest of the loaded script
     */
    public String loadScript(LuaScript script) {
        String content = script.getScriptContent();
        String sha = scriptExecutor.scriptLoad(content);
        script.setSha(sha);
        shaCache.put(script.getAlgorithm(), sha);
        logger.debug("Loaded script for {}: sha={}", script.getAlgorithm(), sha);
        return sha;
    }

    /**
     * Gets the cached SHA digest for a given algorithm.
     *
     * @param algorithm the rate limiting algorithm
     * @return the SHA digest, or null if not loaded
     */
    public String getSha(Algorithm algorithm) {
        return shaCache.get(algorithm);
    }

    /**
     * Reloads a script if its SHA digest is missing.
     * Called when Redis returns NOSCRIPT error.
     *
     * @param script the script to reload
     * @return the new SHA digest
     */
    public String reloadScript(LuaScript script) {
        logger.warn("Reloading script for algorithm: {}", script.getAlgorithm());
        return loadScript(script);
    }

    /**
     * Clears all cached SHA digests.
     * Should be called when Redis is restarted or scripts are flushed.
     */
    public void clearCache() {
        shaCache.clear();
        for (LuaScript script : LuaScript.values()) {
            script.setSha(null);
        }
        logger.info("Cleared all cached script SHAs");
    }

    /**
     * Checks if a script is loaded for the given algorithm.
     *
     * @param algorithm the rate limiting algorithm
     * @return true if the script SHA is cached
     */
    public boolean isLoaded(Algorithm algorithm) {
        return shaCache.containsKey(algorithm);
    }
}
