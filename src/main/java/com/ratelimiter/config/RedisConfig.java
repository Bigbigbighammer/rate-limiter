package com.ratelimiter.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Redis connection configuration.
 * Supports standalone, cluster, and sentinel modes.
 */
public class RedisConfig {

    private String mode = "standalone";
    private String host = "localhost";
    private int port = 6379;
    private String password = "";
    private int timeout = 50;
    private List<String> nodes = new ArrayList<>();
    private LettucePoolConfig lettuce = new LettucePoolConfig();

    /**
     * Default constructor.
     */
    public RedisConfig() {
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public int getTimeout() {
        return timeout;
    }

    public void setTimeout(int timeout) {
        this.timeout = timeout;
    }

    public List<String> getNodes() {
        return nodes;
    }

    public void setNodes(List<String> nodes) {
        this.nodes = nodes != null ? new ArrayList<>(nodes) : new ArrayList<>();
    }

    public LettucePoolConfig getLettuce() {
        return lettuce;
    }

    public void setLettuce(LettucePoolConfig lettuce) {
        this.lettuce = lettuce;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RedisConfig that = (RedisConfig) o;
        return port == that.port &&
                timeout == that.timeout &&
                Objects.equals(mode, that.mode) &&
                Objects.equals(host, that.host) &&
                Objects.equals(password, that.password) &&
                Objects.equals(nodes, that.nodes) &&
                Objects.equals(lettuce, that.lettuce);
    }

    @Override
    public int hashCode() {
        return Objects.hash(mode, host, port, password, timeout, nodes, lettuce);
    }

    @Override
    public String toString() {
        return "RedisConfig{" +
                "mode='" + mode + '\'' +
                ", host='" + host + '\'' +
                ", port=" + port +
                ", timeout=" + timeout +
                ", nodes=" + nodes +
                ", lettuce=" + lettuce +
                '}';
    }

    /**
     * Lettuce connection pool configuration.
     */
    public static class LettucePoolConfig {
        private PoolConfig pool = new PoolConfig();

        public LettucePoolConfig() {
        }

        public PoolConfig getPool() {
            return pool;
        }

        public void setPool(PoolConfig pool) {
            this.pool = pool;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            LettucePoolConfig that = (LettucePoolConfig) o;
            return Objects.equals(pool, that.pool);
        }

        @Override
        public int hashCode() {
            return Objects.hash(pool);
        }

        @Override
        public String toString() {
            return "LettucePoolConfig{" +
                    "pool=" + pool +
                    '}';
        }
    }

    /**
     * Pool configuration for Redis connections.
     */
    public static class PoolConfig {
        private int maxActive = 50;
        private int maxIdle = 20;
        private int minIdle = 5;

        public PoolConfig() {
        }

        public int getMaxActive() {
            return maxActive;
        }

        public void setMaxActive(int maxActive) {
            this.maxActive = maxActive;
        }

        public int getMaxIdle() {
            return maxIdle;
        }

        public void setMaxIdle(int maxIdle) {
            this.maxIdle = maxIdle;
        }

        public int getMinIdle() {
            return minIdle;
        }

        public void setMinIdle(int minIdle) {
            this.minIdle = minIdle;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            PoolConfig that = (PoolConfig) o;
            return maxActive == that.maxActive &&
                    maxIdle == that.maxIdle &&
                    minIdle == that.minIdle;
        }

        @Override
        public int hashCode() {
            return Objects.hash(maxActive, maxIdle, minIdle);
        }

        @Override
        public String toString() {
            return "PoolConfig{" +
                    "maxActive=" + maxActive +
                    ", maxIdle=" + maxIdle +
                    ", minIdle=" + minIdle +
                    '}';
        }
    }
}
