---
name: distributed-rate-limiter
description: 分布式限流器中间件设计文档
type: project
---

# 分布式限流器中间件设计文档

## 一、项目概述

### 1.1 目标
设计并实现一个高性能、高可用的分布式限流器中间件，支持多种限流算法和灵活的规则配置。

### 1.2 核心需求

| 需求 | 描述 |
|------|------|
| 分布式限流 | 支持多节点部署，计数器存储在Redis |
| 多种限流算法 | 支持令牌桶、滑动窗口、固定窗口等 |
| 多限流粒度 | 支持全局/API/用户/IP/用户分组等维度 |
| 低延迟 | P99延迟 < 10ms |
| 低内存占用 | 对象复用、规则缓存 |
| 高容错性 | Redis故障时自动降级 |
| 竞争问题处理 | 使用Lua脚本保证原子性 |
| 明确异常信息 | 被限流时返回详细的429响应 |

---

## 二、整体架构

### 2.1 架构图

```
┌─────────────────────────────────────────────────────────────┐
│                      应用层 (业务系统)                        │
└─────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────┐
│                   RateLimiter Middleware                     │
│                                                              │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────────────┐  │
│  │ Rule Engine │  │ Algorithm   │  │ Fallback Manager    │  │
│  │ (规则引擎)   │  │ (算法策略)   │  │ (降级管理器)        │  │
│  └─────────────┘  └─────────────┘  └─────────────────────┘  │
│                                                              │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────────────┐  │
│  │ Key Builder │  │ Redis       │  │ Response Builder    │  │
│  │ (Key构建器)  │  │ Executor    │  │ (响应构建器)        │  │
│  └─────────────┘  └─────────────┘  └─────────────────────┘  │
│                                                              │
└─────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────┐
│                   Redis Cluster (分布式存储)                  │
│                                                              │
│    ┌─────────┐    ┌─────────┐    ┌─────────┐               │
│    │ Node 1  │    │ Node 2  │    │ Node 3  │               │
│    └─────────┘    └─────────┘    └─────────┘               │
└─────────────────────────────────────────────────────────────┘
```

### 2.2 请求处理流程

```
┌──────────────┐     ┌──────────────┐     ┌──────────────┐
│   请求到达    │────▶│  提取请求特征  │────▶│  规则匹配    │
└──────────────┘     └──────────────┘     └──────────────┘
                                                 │
                                                 ▼
┌──────────────┐     ┌──────────────┐     ┌──────────────┐
│   返回结果    │◀────│  构建响应     │◀────│  执行限流    │
└──────────────┘     └──────────────┘     └──────────────┘
                            │                     │
                            │                     ▼
                            │              ┌──────────────┐
                            │              │ Redis正常?   │
                            │              └──────────────┘
                            │                 │         │
                            │                 ▼         ▼
                            │         ┌──────────┐ ┌──────────┐
                            │         │ Redis    │ │ 本地降级  │
                            │         │ 限流     │ │ 限流     │
                            │         └──────────┘ └──────────┘
                            │                 │         │
                            └─────────────────┴─────────┘
```

---

## 三、核心模块设计

### 3.1 规则引擎 (Rule Engine)

#### 3.1.1 规则模型

```java
public class RateLimitRule {
    private String ruleId;              // 规则唯一标识
    private String name;                // 规则名称
    private int priority;               // 优先级，数字越小越优先

    // 限流维度
    private List<Dimension> dimensions; // 限流维度组合

    // 限流配置
    private Algorithm algorithm;        // 算法类型
    private long limit;                 // 配额上限
    private long windowSize;            // 时间窗口大小(毫秒)
    private Long refillRate;            // 令牌补充速率(令牌桶用)

    // 生效条件
    private Condition condition;        // 生效条件

    // 状态
    private boolean enabled;            // 是否启用
}
```

#### 3.1.2 维度类型

```java
public enum DimensionType {
    GLOBAL,         // 全局
    API,            // 接口路径
    USER,           // 用户ID
    IP,             // 来源IP
    HEADER,         // 请求头
    PARAM,          // 请求参数
    USER_GROUP      // 用户分组（VIP/普通用户）
}
```

#### 3.1.3 多规则匹配策略

```java
public enum MatchStrategy {
    ALL,      // 全部检查，任一拒绝则拒绝
    STRICT,   // 使用最严格的配额
    FIRST     // 使用优先级最高的规则
}
```

#### 3.1.4 Key生成规则

```
格式: rate_limit:{ruleId}:{dimension1}:{value1}:{dimension2}:{value2}

示例:
- 全局限流: rate_limit:rule-001:global
- IP+API: rate_limit:rule-002:ip:192.168.1.1:api:/api/login
- 用户+API: rate_limit:rule-003:user:12345:api:/api/orders
```

### 3.2 限流算法 (Algorithm)

#### 3.2.1 算法策略模式

```java
public interface RateLimitAlgorithm {
    /**
     * 执行限流检查
     * @return 限流结果
     */
    RateLimitResult tryAcquire(RateLimitContext context);
}
```

#### 3.2.2 支持的算法

| 算法 | 适用场景 | 特点 |
|------|----------|------|
| TOKEN_BUCKET | 通用场景 | 允许突发流量，平滑限流 |
| SLIDING_WINDOW | 精确控制 | 近似滑动窗口，内存占用小 |
| FIXED_WINDOW | 简单场景 | 实现简单，有边界突发问题 |
| LEAKY_BUCKET | 流量整形 | 输出流量绝对平滑 |

#### 3.2.3 令牌桶算法 Lua脚本

```lua
-- KEYS[1]: 限流Key
-- ARGV[1]: 桶容量
-- ARGV[2]: 令牌补充速率(令牌/毫秒)
-- ARGV[3]: 当前时间戳(毫秒)
-- ARGV[4]: 请求令牌数

local key = KEYS[1]
local capacity = tonumber(ARGV[1])
local rate = tonumber(ARGV[2])
local now = tonumber(ARGV[3])
local requested = tonumber(ARGV[4])

-- 获取当前状态
local last_refill = tonumber(redis.call('HGET', key, 'last_refill') or now)
local tokens = tonumber(redis.call('HGET', key, 'tokens') or capacity)

-- 计算令牌补充
local elapsed = math.max(0, now - last_refill)
local refill = elapsed * rate
tokens = math.min(capacity, tokens + refill)

-- 判断是否允许
if tokens >= requested then
    tokens = tokens - requested
    redis.call('HMSET', key, 'tokens', tokens, 'last_refill', now)
    redis.call('PEXPIRE', key, 60000)
    return {1, tokens}  -- 允许，返回剩余令牌
else
    return {0, tokens}  -- 拒绝，返回当前令牌数
end
```

#### 3.2.4 滑动窗口算法 Lua脚本

```lua
-- KEYS[1]: 当前窗口Key
-- KEYS[2]: 前一窗口Key
-- ARGV[1]: 窗口大小(毫秒)
-- ARGV[2]: 当前时间戳(毫秒)
-- ARGV[3]: 限制数量

local current_key = KEYS[1]
local previous_key = KEYS[2]
local window_size = tonumber(ARGV[1])
local now = tonumber(ARGV[2])
local limit = tonumber(ARGV[3])

-- 获取当前窗口和前一窗口计数
local current_count = tonumber(redis.call('GET', current_key) or 0)
local previous_count = tonumber(redis.call('GET', previous_key) or 0)

-- 计算滑动窗口内的请求数
local window_start = math.floor(now / window_size) * window_size
local elapsed = now - window_start
local weight = 1 - (elapsed / window_size)

local estimated_count = current_count + (previous_count * weight)

if estimated_count < limit then
    redis.call('INCR', current_key)
    redis.call('PEXPIRE', current_key, window_size * 2)
    return {1, limit - estimated_count - 1}
else
    return {0, 0}
end
```

### 3.3 降级管理器 (Fallback Manager)

#### 3.3.1 多层容错机制

```
┌─────────────────────────────────────────────────┐
│                   限流请求                       │
└─────────────────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────┐
│  1. 尝试连接 Redis (超时50ms)                    │
└─────────────────────────────────────────────────┘
                       │
         ┌─────────────┴─────────────┐
         │ 成功                       │ 失败/超时
         ▼                           ▼
┌─────────────────┐    ┌─────────────────────────┐
│  Redis 限流      │    │  2. 本地限流降级         │
│  (分布式精确)    │    │  (Guava RateLimiter)    │
└─────────────────┘    └─────────────────────────┘
                                  │
                    ┌─────────────┴─────────────┐
                    │ 本地限流可用               │ 本地限流不可用
                    ▼                           ▼
              ┌───────────┐           ┌─────────────────┐
              │ 本地限流   │           │ 3. 最终降级策略  │
              └───────────┘           │ (PASS/DENY)     │
                                      └─────────────────┘
```

#### 3.3.2 熔断机制

```java
public class CircuitBreaker {
    private int failureThreshold = 5;      // 连续失败阈值
    private long resetTimeout = 30000;     // 熔断后重试时间(ms)

    private int failureCount = 0;
    private long lastFailureTime = 0;
    private CircuitState state = CircuitState.CLOSED;

    public enum CircuitState {
        CLOSED,     // 正常状态
        OPEN,       // 熔断状态
        HALF_OPEN   // 半开状态，尝试恢复
    }
}
```

### 3.4 响应构建器 (Response Builder)

#### 3.4.1 标准响应格式

```json
HTTP/1.1 429 Too Many Requests
Content-Type: application/json
Retry-After: 60

{
  "code": 42900,
  "message": "请求过于频繁，请稍后重试",
  "data": {
    "limit": 100,
    "remaining": 0,
    "resetAt": "2024-01-15T10:30:00Z",
    "retryAfter": 60,
    "rule": "用户级API限流",
    "key": "user:12345:/api/orders"
  }
}
```

#### 3.4.2 响应字段说明

| 字段 | 类型 | 说明 |
|------|------|------|
| code | int | 业务错误码 |
| message | string | 用户友好提示 |
| data.limit | long | 配额上限 |
| data.remaining | long | 剩余配额 |
| data.resetAt | string | 配额重置时间(ISO8601) |
| data.retryAfter | int | 建议重试等待秒数 |
| data.rule | string | 触发的限流规则名称 |
| data.key | string | 限流键(调试用) |

#### 3.4.3 自定义响应支持

```java
public interface RateLimitResponseFormatter {
    String format(RateLimitResult result, RateLimitContext context);
}
```

---

## 四、性能优化设计

### 4.1 延迟优化

| 优化点 | 措施 | 目标延迟 |
|--------|------|----------|
| 规则匹配 | 预排序、Trie树路径匹配 | < 1ms |
| Key构建 | StringBuilder复用 | < 0.1ms |
| Redis调用 | Lua脚本、Pipeline | < 5ms |
| 响应构建 | 预定义模板 | < 0.5ms |

**总目标: P99 < 10ms**

### 4.2 内存优化

```java
// 上下文对象池
public class RateLimitContext {
    private static final ThreadLocal<RateLimitContext> CACHE =
        ThreadLocal.withInitial(RateLimitContext::new);

    private StringBuilder keyBuilder = new StringBuilder(128);

    public void reset() {
        keyBuilder.setLength(0);
    }
}
```

### 4.3 Redis连接优化

```yaml
redis:
  lettuce:
    pool:
      max-active: 50
      max-idle: 20
      min-idle: 5
    timeout: 50ms
```

### 4.4 Pipeline优化

```java
// 多规则检查使用Pipeline
public List<RateLimitResult> batchCheck(List<RateLimitRule> rules) {
    return redisPipeline.execute(pipeline -> {
        List<RedisFuture<?>> futures = new ArrayList<>();
        for (RateLimitRule rule : rules) {
            futures.add(pipeline.evalsha(scriptSha, keys, args));
        }
        return futures.stream()
            .map(this::parseResult)
            .collect(Collectors.toList());
    });
}
```

---

## 五、配置设计

### 5.1 完整配置示例

```yaml
rate-limiter:
  # Redis配置
  redis:
    mode: cluster                    # standalone/cluster/sentinel
    nodes:
      - 192.168.1.1:6379
      - 192.168.1.2:6379
      - 192.168.1.3:6379
    password: ${REDIS_PASSWORD}
    timeout: 50
    lettuce:
      pool:
        max-active: 50
        max-idle: 20
        min-idle: 5

  # 规则配置
  rules:
    - ruleId: rule-001
      name: "全局限流"
      priority: 1
      dimensions:
        - type: GLOBAL
      algorithm: TOKEN_BUCKET
      limit: 10000
      refillRate: 100
      windowSize: 60000
      enabled: true

    - ruleId: rule-002
      name: "登录接口IP限流"
      priority: 10
      dimensions:
        - type: IP
        - type: API
          pattern: /api/login
      algorithm: SLIDING_WINDOW
      limit: 10
      windowSize: 60000
      enabled: true

    - ruleId: rule-003
      name: "用户API限流-普通用户"
      priority: 20
      dimensions:
        - type: USER
        - type: API
          pattern: /api/**
      algorithm: TOKEN_BUCKET
      limit: 100
      refillRate: 10
      windowSize: 60000
      condition:
        userGroup: NORMAL
      enabled: true

    - ruleId: rule-004
      name: "用户API限流-VIP用户"
      priority: 20
      dimensions:
        - type: USER
        - type: USER_GROUP
          group: VIP
        - type: API
          pattern: /api/**
      algorithm: TOKEN_BUCKET
      limit: 500
      refillRate: 50
      windowSize: 60000
      enabled: true

  # 规则匹配策略
  match-strategy: ALL                # ALL/STRICT/FIRST

  # 降级配置
  fallback:
    enabled: true
    local-limiter: true
    local-capacity: 100
    local-refill-rate: 10
    final-strategy: PASS             # PASS/DENY

  # 熔断配置
  circuit-breaker:
    enabled: true
    failure-threshold: 5
    reset-timeout: 30000

  # 性能配置
  performance:
    pipeline-enabled: true
    pipeline-batch-size: 10
    local-cache-enabled: true
    context-pool-enabled: true

  # 响应配置
  response:
    include-key: false               # 是否在响应中包含限流Key
    custom-formatter: null           # 自定义响应格式化器类名
```

---

## 六、接口设计

### 6.1 核心API

```java
public interface RateLimiter {
    /**
     * 尝试获取许可
     * @param request 限流请求
     * @return 限流结果
     */
    RateLimitResult tryAcquire(RateLimitRequest request);

    /**
     * 批量检查多个规则
     * @param request 限流请求
     * @param ruleIds 规则ID列表
     * @return 限流结果列表
     */
    List<RateLimitResult> tryAcquire(RateLimitRequest request, List<String> ruleIds);
}

public interface RateLimitRuleManager {
    /**
     * 加载所有规则
     */
    void loadRules();

    /**
     * 添加规则
     * @param rule 规则
     */
    void addRule(RateLimitRule rule);

    /**
     * 更新规则
     * @param rule 规则
     */
    void updateRule(RateLimitRule rule);

    /**
     * 删除规则
     * @param ruleId 规则ID
     */
    void removeRule(String ruleId);

    /**
     * 获取匹配的规则
     * @param request 限流请求
     * @return 匹配的规则列表
     */
    List<RateLimitRule> matchRules(RateLimitRequest request);
}
```

### 6.2 请求/响应模型

```java
public class RateLimitRequest {
    private String userId;            // 用户ID
    private String userGroup;         // 用户分组
    private String ip;                // 来源IP
    private String apiPath;           // API路径
    private Map<String, String> headers;   // 请求头
    private Map<String, String> params;    // 请求参数
    private int tokens = 1;           // 请求令牌数
}

public class RateLimitResult {
    private boolean allowed;          // 是否允许
    private long limit;               // 配额上限
    private long remaining;           // 剩余配额
    private long resetAt;             // 重置时间戳
    private int retryAfter;           // 重试等待秒数
    private String ruleId;            // 匹配的规则ID
    private String ruleName;          // 规则名称
    private String key;               // 限流Key
    private String rejectReason;      // 拒绝原因
}
```

---

## 七、技术栈

| 组件 | 选择 | 说明 |
|------|------|------|
| 语言 | Java 11+ | LTS版本 |
| 构建工具 | Maven | 主流构建工具 |
| Redis客户端 | Lettuce | 异步、支持Cluster |
| 本地限流 | Guava RateLimiter | 成熟稳定 |
| 配置解析 | SnakeYAML | YAML配置解析 |
| 日志 | SLF4J + Logback | 主流日志框架 |
| 单元测试 | JUnit 5 + Mockito | 测试框架 |

---

## 八、项目结构

```
rate-limiter/
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/ratelimiter/
│   │   │       ├── RateLimiter.java              # 核心接口
│   │   │       ├── RateLimiterImpl.java          # 核心实现
│   │   │       ├── config/                       # 配置模块
│   │   │       │   ├── RateLimiterConfig.java
│   │   │       │   └── RateLimiterProperties.java
│   │   │       ├── rule/                         # 规则模块
│   │   │       │   ├── RateLimitRule.java
│   │   │       │   ├── Dimension.java
│   │   │       │   ├── RuleManager.java
│   │   │       │   └── RuleMatcher.java
│   │   │       ├── algorithm/                    # 算法模块
│   │   │       │   ├── RateLimitAlgorithm.java
│   │   │       │   ├── TokenBucketAlgorithm.java
│   │   │       │   ├── SlidingWindowAlgorithm.java
│   │   │       │   └── FixedWindowAlgorithm.java
│   │   │       ├── executor/                     # 执行模块
│   │   │       │   ├── RedisExecutor.java
│   │   │       │   └── LuaScriptManager.java
│   │   │       ├── fallback/                     # 降级模块
│   │   │       │   ├── FallbackManager.java
│   │   │       │   ├── LocalRateLimiter.java
│   │   │       │   └── CircuitBreaker.java
│   │   │       ├── response/                     # 响应模块
│   │   │       │   ├── RateLimitResponse.java
│   │   │       │   └── ResponseBuilder.java
│   │   │       └── util/                         # 工具类
│   │   │           ├── KeyBuilder.java
│   │   │           └── RateLimitContext.java
│   │   └── resources/
│   │       ├── rate-limiter-default.yml          # 默认配置
│   │       └── scripts/                          # Lua脚本
│   │           ├── token_bucket.lua
│   │           ├── sliding_window.lua
│   │           └── fixed_window.lua
│   └── test/
│       └── java/
│           └── com/ratelimiter/
│               ├── RateLimiterTest.java
│               ├── RuleManagerTest.java
│               └── AlgorithmTest.java
├── docs/
│   └── superpowers/
│       └── specs/
├── pom.xml
└── README.md
```

---

## 九、后续扩展

### 9.1 短期扩展
- Spring Boot Starter 自动配置
- 监控指标暴露 (Micrometer)
- 动态规则API接口

### 9.2 长期扩展
- 配置中心集成 (Nacos/Apollo)
- 分布式限流协调器
- 限流事件通知
- 管理控制台
