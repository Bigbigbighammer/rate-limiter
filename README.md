# Distributed Rate Limiter

A high-performance distributed rate limiting middleware built with Java 11, Redis (Lettuce), and Guava.

## Features

- **Multiple algorithms**: Token Bucket, Sliding Window, Fixed Window
- **Multi-dimensional rate limiting**: Global, API, User, IP, Header, Param, User Group
- **Fallback with circuit breaker**: Automatic local rate limiting when Redis is unavailable
- **Dynamic rule management**: Add, update, remove rules at runtime
- **Flexible matching strategies**: ALL, STRICT, FIRST
- **Batch processing**: Check multiple requests in one call

## Architecture

```
com.ratelimiter
├── config/          # Configuration (Redis, Fallback, Properties)
├── core/            # Core rate limiter interface and implementation
├── executor/        # Redis Lua script execution
├── fallback/        # Circuit breaker, local limiter, fallback manager
├── model/           # Request, Response, Result models
├── response/        # Response formatting (JSON, extensible)
├── rule/            # Rules, dimensions, matching
└── util/            # KeyBuilder, TimeUtils
```

## Quick Start

### Configuration

Create `rate-limiter.yml`:

```yaml
redis:
  mode: standalone
  host: localhost
  port: 6379
  timeout: 50

rules:
  - ruleId: api-global
    name: API Global Limit
    priority: 0
    algorithm: FIXED_WINDOW
    limit: 1000
    windowSize: 60000
    enabled: true
    dimensions:
      - type: API
        pattern: "/api/**"

fallback:
  enabled: true
  localLimiter: true
  localCapacity: 100
  localRefillRate: 10
  finalStrategy: PASS
```

### Usage

```java
// Initialize with properties
RateLimiterProperties props = loadConfig();
RateLimiterImpl rateLimiter = new RateLimiterImpl(props);

// Check a request
RateLimitRequest request = RateLimitRequest.builder()
    .userId("user-123")
    .apiPath("/api/v1/resource")
    .ip("192.168.1.1")
    .tokens(1)
    .build();

RateLimitResult result = rateLimiter.check(request);
if (!result.isAllowed()) {
    // Request rejected
    long retryAfter = result.getRetryAfter();
}

// Get formatted response
RateLimitResponse response = rateLimiter.checkAndFormat(request);

// Dynamic rule management
rateLimiter.getRuleManager().addRule(newRule);
rateLimiter.getRuleManager().removeRule("old-rule-id");
```

## Algorithms

| Algorithm | Description | Use Case |
|-----------|-------------|----------|
| Token Bucket | Burst-friendly, token refill | API rate limiting |
| Sliding Window | Smooth weighted counting | Precise rate control |
| Fixed Window | Simple counter per window | High-throughput scenarios |

## Fallback Strategy

When Redis is unavailable:
1. Circuit breaker detects failures (configurable threshold)
2. Switches to local Guava RateLimiter
3. Falls back to configurable PASS/DENY strategy

## Building

```bash
mvn clean compile
mvn test
```

## Dependencies

- Java 11+
- Redis 6.0+
- Lettuce 6.2.6 (Redis client)
- Guava 32.1.3 (local rate limiting)
- SnakeYAML 2.2 (configuration)
- SLF4J + Logback (logging)
- JUnit 5 + Mockito (testing)
