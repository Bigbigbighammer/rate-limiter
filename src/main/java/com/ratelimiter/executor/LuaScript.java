package com.ratelimiter.executor;

import com.ratelimiter.rule.Algorithm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

/**
 * Enum representing Lua scripts for rate limiting algorithms.
 * Each script runs atomically in Redis to ensure no race conditions.
 */
public enum LuaScript {
    TOKEN_BUCKET(Algorithm.TOKEN_BUCKET, "scripts/token_bucket.lua"),
    SLIDING_WINDOW(Algorithm.SLIDING_WINDOW, "scripts/sliding_window.lua"),
    FIXED_WINDOW(Algorithm.FIXED_WINDOW, "scripts/fixed_window.lua");

    private static final Logger logger = LoggerFactory.getLogger(LuaScript.class);

    private final Algorithm algorithm;
    private final String scriptPath;
    private String scriptContent;
    private String sha;

    LuaScript(Algorithm algorithm, String scriptPath) {
        this.algorithm = algorithm;
        this.scriptPath = scriptPath;
    }

    /**
     * Gets the algorithm associated with this script.
     *
     * @return the Algorithm enum value
     */
    public Algorithm getAlgorithm() {
        return algorithm;
    }

    /**
     * Gets the classpath path to the script file.
     *
     * @return the script file path
     */
    public String getScriptPath() {
        return scriptPath;
    }

    /**
     * Loads and returns the script content from the classpath.
     * The content is cached after the first load.
     *
     * @return the Lua script content
     * @throws IllegalStateException if the script cannot be loaded
     */
    public String getScriptContent() {
        if (scriptContent == null) {
            scriptContent = loadScriptContent();
        }
        return scriptContent;
    }

    /**
     * Gets the SHA digest of the loaded script for Redis script caching.
     *
     * @return the SHA digest, or null if not set
     */
    public String getSha() {
        return sha;
    }

    /**
     * Sets the SHA digest after loading the script into Redis.
     *
     * @param sha the SHA digest returned by Redis SCRIPT LOAD command
     */
    public void setSha(String sha) {
        this.sha = sha;
    }

    /**
     * Loads the script content from the classpath.
     *
     * @return the script content as a string
     * @throws IllegalStateException if the script file cannot be found or read
     */
    private String loadScriptContent() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(scriptPath)) {
            if (is == null) {
                throw new IllegalStateException("Script not found: " + scriptPath);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                return reader.lines().collect(Collectors.joining("\n"));
            }
        } catch (IOException e) {
            logger.error("Failed to load Lua script: {}", scriptPath, e);
            throw new IllegalStateException("Failed to load Lua script: " + scriptPath, e);
        }
    }

    /**
     * Finds the LuaScript for a given Algorithm.
     *
     * @param algorithm the algorithm to find the script for
     * @return the corresponding LuaScript
     * @throws IllegalArgumentException if no script exists for the algorithm
     */
    public static LuaScript fromAlgorithm(Algorithm algorithm) {
        for (LuaScript script : values()) {
            if (script.algorithm == algorithm) {
                return script;
            }
        }
        throw new IllegalArgumentException("No Lua script found for algorithm: " + algorithm);
    }
}
