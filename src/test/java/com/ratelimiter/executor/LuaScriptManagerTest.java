package com.ratelimiter.executor;

import com.ratelimiter.rule.Algorithm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LuaScriptManagerTest {

    private LuaScriptManager manager;
    private String loadedScript;

    @BeforeEach
    void setUp() {
        loadedScript = null;
        manager = new LuaScriptManager(script -> {
            loadedScript = script;
            return "mock-sha-" + script.hashCode();
        });
    }

    @Test
    void shouldRejectNullScriptExecutor() {
        assertThrows(IllegalArgumentException.class, () -> new LuaScriptManager(null));
    }

    @Test
    void shouldLoadAllScripts() {
        manager.loadAllScripts();
        // Verify scripts that have LuaScript enum entries
        for (LuaScript script : LuaScript.values()) {
            Algorithm algorithm = script.getAlgorithm();
            assertTrue(manager.isLoaded(algorithm));
            assertNotNull(manager.getSha(algorithm));
        }
    }

    @Test
    void shouldLoadIndividualScript() {
        String sha = manager.loadScript(LuaScript.TOKEN_BUCKET);
        assertNotNull(sha);
        assertTrue(manager.isLoaded(Algorithm.TOKEN_BUCKET));
        assertEquals(sha, manager.getSha(Algorithm.TOKEN_BUCKET));
    }

    @Test
    void shouldReturnNullForUnloadedAlgorithm() {
        assertNull(manager.getSha(Algorithm.TOKEN_BUCKET));
        assertFalse(manager.isLoaded(Algorithm.TOKEN_BUCKET));
    }

    @Test
    void shouldClearCache() {
        manager.loadAllScripts();
        assertFalse(manager.getSha(Algorithm.TOKEN_BUCKET) == null);

        manager.clearCache();

        assertNull(manager.getSha(Algorithm.TOKEN_BUCKET));
        assertNull(manager.getSha(Algorithm.SLIDING_WINDOW));
        assertNull(manager.getSha(Algorithm.FIXED_WINDOW));
    }

    @Test
    void shouldReloadScript() {
        String sha1 = manager.loadScript(LuaScript.TOKEN_BUCKET);
        String sha2 = manager.reloadScript(LuaScript.TOKEN_BUCKET);
        assertNotNull(sha2);
    }
}
