package com.ratelimiter.util;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Utility class for time operations.
 * Provides methods to get current time and allows time override for testing purposes.
 */
public final class TimeUtils {

    /**
     * Holder for the overridden time value.
     * Uses AtomicReference for thread-safe access.
     * When null, the real system time is used.
     */
    private static final AtomicReference<Long> overriddenTime = new AtomicReference<>(null);

    /**
     * Private constructor to prevent instantiation.
     */
    private TimeUtils() {
    }

    /**
     * Returns the current time in milliseconds.
     * If a fixed time has been set via setCurrentTimeMillis(), returns that fixed time.
     * Otherwise, returns System.currentTimeMillis().
     *
     * @return current time in milliseconds
     */
    public static long currentTimeMillis() {
        Long fixedTime = overriddenTime.get();
        return fixedTime != null ? fixedTime : System.currentTimeMillis();
    }

    /**
     * Sets a fixed time for testing purposes.
     * After calling this method, currentTimeMillis() will return the specified time
     * until reset() is called.
     *
     * @param time the fixed time in milliseconds to use
     */
    public static void setCurrentTimeMillis(long time) {
        overriddenTime.set(time);
    }

    /**
     * Resets the time override, causing currentTimeMillis() to return the real system time.
     */
    public static void reset() {
        overriddenTime.set(null);
    }

    /**
     * Checks if time is currently overridden.
     *
     * @return true if a fixed time is set, false otherwise
     */
    public static boolean isOverridden() {
        return overriddenTime.get() != null;
    }
}
