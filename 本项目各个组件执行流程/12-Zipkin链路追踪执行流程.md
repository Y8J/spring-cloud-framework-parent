# Zipkin 链路追踪执行流程详解

> Zipkin 2.24 | Micrometer Tracing + Brave | 端口：9411 | 存储：MySQL

---

## 一、角色定位

Zipkin 在本项目中承担**分布式链路追踪**职责：

| 角色 | 说明 |
|------|------|
| **TraceId 生成与透传** | 每个请求从 Gateway 入口生成全局唯一 TraceId，跨服务透传 |
| **Span 数据收集** | 每个服务自动采集调用耗时、状态、标签等信息 |
| **集中存储与查询** | 所有 Span 数据上报至 Zipkin Server，持久化到 MySQL |
| **调用链可视化** | 通过 Zipkin UI 查看完整的服务调用拓扑和耗时分布 |

---

## 二、整体架构

```
┌─────────────────────────────────────────────────────────────────────┐
│                        外部请求                                      │
│                          │                                           │
│                          ▼                                           │
│  ┌──────────────────────────────────────────────────────────────┐   │
│  │                    Gateway (8080)                             │   │
│  │  ① 生成 TraceId + SpanId                                     │   │
│  │  ② 通过 HTTP Header 透传：traceparent, tracestate            │   │
│  └───────────────────────┬──────────────────────────────────────┘   │
│                          │                                           │
│          ┌───────────────┼───────────────┐                          │
│          │               │               │                          │
│          ▼               ▼               ▼                          │
│  ┌──────────┐    ┌──────────┐    ┌──────────┐                      │
│  │  Auth    │    │  User    │    │  Order   │   ...                 │
│  │ (8081)   │    │ (8082)   │    │ (8085)   │                      │
│  │          │    │          │    │          │                      │
│  │ ③ 自动创建子 Span       │    │ ⑤ Feign 调用透传 TraceId      │
│  │ ④ 记录耗时+状态         │    │ ⑥ 自动上报至 Zipkin           │
│  └────┬─────┘    └────┬─────┘    └────┬─────┘                      │
│       │               │               │                             │
│       └───────────────┼───────────────┘                             │
│                       │                                             │
│                       ▼ HTTP POST /api/v2/spans                     │
│              ┌────────────────┐                                     │
│              │  Zipkin Server │                                     │
│              │  端口: 9411    │                                     │
│              │  ┌──────────┐  │                                     │
│              │  │  MySQL   │  │  ← 持久化存储                       │
│              │  │ (zipkin  │  │                                     │
│              │  │  数据库) │  │                                     │
│              │  └──────────┘  │                                     │
│              └────────────────┘                                     │
│                       │                                             │
│                       ▼                                             │
│              浏览器访问 http://localhost:9411                       │
│              查看调用链拓扑 + 各 Span 耗时                          │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 三、技术栈说明

### 3.1 Spring Cloud 2022.x 的重大变更

```
Spring Cloud 2021.x 及之前：
    Spring Cloud Sleuth → 负责 TraceId/Span 管理
    Zipkin Brave        → 负责数据上报

Spring Cloud 2022.x 起（本项目使用）：
    ❌ Spring Cloud Sleuth 已移除
    ✅ Micrometer Tracing  → 统一追踪 API（替代 Sleuth）
    ✅ Brave               → 作为 Micrometer Tracing 的桥接实现
    ✅ Zipkin Reporter     → 负责数据上报
```

### 3.2 依赖关系

```
spring-boot-starter-web / spring-cloud-starter-gateway
        │
        ▼ (自动配置)
io.micrometer:micrometer-tracing-bridge-brave
        │
        ├── Brave Tracer        ← 创建 Span、管理 TraceContext
        ├── Brave CurrentTraceContext  ← 跨线程透传 TraceId
        └── Brave Propagation   ← W3C Trace Context 格式编码
        │
        ▼
io.zipkin.reporter2:zipkin-reporter-brave
        │
        ├── AsyncZipkinSpanHandler  ← 异步批量上报 Span
        └── Sender (URLConnection)  ← HTTP POST 发送至 Zipkin
```

---

## 四、配置详解

### 4.1 Maven 依赖

所有 6 个业务模块（Gateway、Auth、User、Goods、Order、AI）的 `pom.xml` 均引入：

```xml
<!-- 链路追踪 Micrometer Tracing + Zipkin -->
<dependency>
    <groupId>io.micrometer</groupId>
    <artifactId>micrometer-tracing-bridge-brave</artifactId>
</dependency>
<dependency>
    <groupId>io.zipkin.reporter2</groupId>
    <artifactId>zipkin-reporter-brave</artifactId>
</dependency>
```

> **注意**：Monitor 模块（Spring Boot Admin Server）和 Common 模块**不引入** Zipkin 依赖，它们不需要上报链路数据。

### 4.2 Nacos 共享配置

**文件**：`config/nacos/datasource-config.yml`

```yaml
  # Zipkin 链路追踪
  zipkin:
    base-url: ${ZIPKIN_URL:http://127.0.0.1:9411}
    sender:
      type: web
```

| 配置项 | 值 | 说明 |
|--------|-----|------|
| `spring.zipkin.base-url` | `http://127.0.0.1:9411` | Zipkin Server 地址，支持环境变量 `ZIPKIN_URL` 覆盖 |
| `spring.zipkin.sender.type` | `web` | 使用 HTTP 同步方式上报（默认值） |

### 4.3 自动配置的默认值

以下配置项由 Spring Boot 自动配置提供默认值，**无需显式声明**：

| 配置项 | 默认值 | 说明 |
|--------|--------|------|
| `management.tracing.sampling.probability` | `1.0`（开发环境） | 采样率，1.0 = 全量采集 |
| `spring.zipkin.sender.type` | `web` | 上报方式 |
| `spring.zipkin.compression.enabled` | `true` | 开启 gzip 压缩上报 |
| `management.tracing.baggage.remote-fields` | 无 | 跨服务透传的自定义字段 |

---

## 五、执行流程

### 5.1 一次完整请求的链路追踪时序图

```mermaid
sequenceDiagram
    participant Client as 客户端
    participant Gateway as Gateway:8080
    participant Auth as Auth:8081
    participant Order as Order:8085
    participant Goods as Goods:8084
    participant Zipkin as Zipkin:9411
    participant MySQL as MySQL(zipkin库)

    Client->>Gateway: GET /api/order/1
    Note over Gateway: ① Tracer 自动创建 Root Span
    Note over Gateway: TraceId: a1b2c3, SpanId: d4e5f6
    Gateway->>Gateway: 路由匹配，解析请求

    Gateway->>Auth: GET /auth/validate (Feign)
    Note over Gateway: ② traceparent Header 自动注入
    Note over Gateway: traceparent: 00-a1b2c3-d4e5f6-01
    Auth->>Auth: ③ 自动创建子 Span
    Auth->>Auth: JWT 校验逻辑
    Auth-->>Gateway: 校验通过
    Note over Auth: ④ Span 结束，记录耗时

    Gateway->>Order: GET /order/1 (Feign)
    Note over Gateway: traceparent 继续透传

    Order->>Order: ⑤ 自动创建子 Span
    Order->>Goods: GET /goods/1 (Feign)
    Note over Order: traceparent 继续透传

    Goods->>Goods: ⑥ 自动创建子 Span
    Goods->>Goods: 查询商品信息
    Goods-->>Order: 商品数据
    Note over Goods: Span 结束

    Order->>Order: 查询订单信息
    Order-->>Gateway: 订单数据
    Note over Order: Span 结束

    Gateway-->>Client: 响应结果
    Note over Gateway: Root Span 结束

    par 各服务异步上报 Span
        Gateway->>Zipkin: POST /api/v2/spans (批量)
        Auth->>Zipkin: POST /api/v2/spans (批量)
        Order->>Zipkin: POST /api/v2/spans (批量)
        Goods->>Zipkin: POST /api/v2/spans (批量)
    end

    Zipkin->>MySQL: INSERT INTO zipkin_spans
    Note over MySQL: 持久化存储
```

### 5.2 TraceId 透传机制

```
请求链路：
  Client → Gateway → Auth → Order → Goods

HTTP Header 透传（W3C Trace Context 标准）：

  traceparent: 00-{traceId}-{parentSpanId}-{traceFlags}
               │   │         │              │
               │   │         │              └── 01 = 采样
               │   │         └── 父 SpanId
               │   └── 全局唯一 TraceId（32位十六进制）
               └── 版本号 00

示例：
  traceparent: 00-a1b2c3d4e5f67890abcdef1234567890-d4e5f67890123456-01
               │   │                                      │                │
               │   │                                      │                └── 采样标志
               │   │                                      └── 当前服务的 ParentSpanId
               │   └── 全链路唯一 TraceId
               └── 版本
```

**透传方式**：

| 场景 | 透传机制 | 说明 |
|------|---------|------|
| Gateway → 下游服务（Feign） | `FeignClient` 自动注入 `traceparent` Header | Brave 的 `TracingFeignCapability` 自动处理 |
| 服务间 Feign 调用 | 同上 | 无需手动编码 |
| RestTemplate 调用 | `RestTemplate` 拦截器自动注入 | Brave 的 `TracingClientHttpRequestInterceptor` |
| 异步线程 | `LazyTraceExecutor` 包装 | 需手动包装线程池 |

---

## 六、代码级分析

### 6.1 完全依赖自动配置

本项目**没有任何手动操作 Tracer/Span/TraceContext 的 Java 代码**。链路追踪能力完全由 Spring Boot 自动配置提供：

```
引入依赖 → 自动配置生效 → 请求自动追踪
                │
                ├── WebMvc: TracingWebMvcAutoConfiguration
                │     └── 自动拦截所有 HTTP 请求，创建 Span
                │
                ├── Feign: TracingFeignClientAutoConfiguration
                │     └── 自动为 Feign 请求注入 traceparent Header
                │
                ├── Gateway: GatewayAutoConfiguration
                │     └── 自动为网关请求创建 Root Span
                │
                └── Async: TracingAsyncAutoConfiguration
                      └── 自动包装 @Async 线程池
```

### 6.2 NacosConfigLogger 中的过滤

**文件**：`spring-cloud-framework-common/common-core/.../NacosConfigLogger.java`

```java
// isInternalKey() 方法中过滤 Zipkin 相关配置
|| key.startsWith("sleuth.")    // 兼容旧版 Sleuth 配置
|| key.startsWith("zipkin.")    // Zipkin 配置
|| key.startsWith("trace.")     // Tracing 配置
```

这三个前缀的配置项在打印 Nacos 配置快照时会被跳过，避免日志中出现大量框架内部配置。

### 6.3 如需手动编程的示例

虽然本项目没有手动操作，但了解 API 有助于排查问题：

```java
// 示例：手动创建自定义 Span（本项目未使用）
@Autowired
private ObservationRegistry observationRegistry;

public void customOperation() {
    Observation.createNotStarted("custom.operation", observationRegistry)
        .lowCardinalityKeyValue("custom.tag", "value")
        .observe(() -> {
            // 业务逻辑
        });
}
```

---

## 七、Docker 部署

### 7.1 docker-compose 配置

**文件**：`docker-compose.yml`

```yaml
  # ==================== Zipkin 链路追踪 ====================
  zipkin:
    image: openzipkin/zipkin:2.24
    container_name: zipkin
    restart: unless-stopped
    ports:
      - "9411:9411"
    environment:
      STORAGE_TYPE: mysql
      MYSQL_HOST: mysql
      MYSQL_TCP_PORT: 3306
      MYSQL_USER: root
      MYSQL_PASS: root123
      MYSQL_DB: zipkin
      MYSQL_USE_SSL: "false"
    depends_on:
      mysql:
        condition: service_healthy
    healthcheck:
      test: ["CMD-SHELL", "curl -f http://localhost:9411/health || exit 1"]
      interval: 15s
      timeout: 10s
      retries: 5
      start_period: 30s
```

### 7.2 关键参数

| 参数 | 值 | 说明 |
|------|-----|------|
| 镜像 | `openzipkin/zipkin:2.24` | Zipkin Server 官方镜像 |
| 容器名 | `zipkin` | |
| 端口 | `9411` | HTTP API + Web UI |
| `STORAGE_TYPE` | `mysql` | 使用 MySQL 持久化（非默认的内存存储） |
| `MYSQL_DB` | `zipkin` | Zipkin 专用数据库，需提前创建 |
| 健康检查 | `curl /health` | 15s 间隔，最多 5 次重试 |
| 依赖 | `mysql` service_healthy | 等 MySQL 就绪后才启动 |

### 7.3 存储方式对比

| 存储类型 | 配置 | 适用场景 | 本项目 |
|---------|------|---------|--------|
| 内存（默认） | 不设 `STORAGE_TYPE` | 开发测试，重启丢失 | ❌ |
| MySQL | `STORAGE_TYPE=mysql` | 生产环境，持久化 | ✅ |
| Elasticsearch | `STORAGE_TYPE=elasticsearch` | 大规模数据，全文搜索 | ❌ |

---

## 八、Span 生命周期详解

### 8.1 一个 Span 从创建到存储的完整路径

```
┌─────────────────────────────────────────────────────────────────┐
│                    Span 生命周期                                  │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  1. 请求到达服务                                                 │
│       │                                                          │
│       ▼                                                          │
│  2. TracingFilter 从 Header 提取或新建 TraceContext               │
│       │  traceparent: 00-{traceId}-{spanId}-01                   │
│       ▼                                                          │
│  3. Brave Tracer 创建 Span                                       │
│       │  Span 包含：name, traceId, spanId, parentSpanId,         │
│       │            timestamp, duration, tags, kind                │
│       ▼                                                          │
│  4. Span 放入当前线程的 ThreadLocal（Scope）                       │
│       │  后续代码可通过 Tracer.currentSpan() 获取                │
│       ▼                                                          │
│  5. 业务逻辑执行                                                 │
│       │  自动记录：HTTP method, URL, status code                 │
│       │  自动记录：Feign 调用目标、耗时                          │
│       │  自动记录：SQL 执行（可选，需配置）                       │
│       ▼                                                          │
│  6. 请求结束时 Span.finish()                                     │
│       │  duration = endTime - startTime                          │
│       ▼                                                          │
│  7. Span 进入 Reporter 队列（内存缓冲区）                         │
│       │  AsyncZipkinSpanHandler 异步处理                         │
│       ▼                                                          │
│  8. Span 编码为 JSON（Zipkin v2 格式）                            │
│       │                                                          │
│       ▼                                                          │
│  9. HTTP POST /api/v2/spans 发送至 Zipkin Server                 │
│       │  Content-Type: application/json                          │
│       │  Content-Encoding: gzip                                  │
│       ▼                                                          │
│  10. Zipkin Server 接收 → 解析 → 写入 MySQL                      │
│       │  INSERT INTO zipkin_spans (...)                          │
│       ▼                                                          │
│  11. Zipkin UI 查询展示                                          │
│       │  http://localhost:9411                                   │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
```

### 8.2 Span 数据结构（JSON 格式）

```json
{
  "traceId": "a1b2c3d4e5f67890abcdef1234567890",
  "id": "d4e5f67890123456",
  "parentId": "abcdef1234567890",
  "kind": "SERVER",
  "name": "get /api/order/1",
  "timestamp": 1721000000000000,
  "duration": 150000,
  "localEndpoint": {
    "serviceName": "spring-cloud-framework-service-order",
    "ipv4": "192.168.1.100"
  },
  "remoteEndpoint": {
    "serviceName": "spring-cloud-framework-gateway"
  },
  "tags": {
    "http.method": "GET",
    "http.path": "/api/order/1",
    "http.status_code": "200",
    "error": ""
  }
}
```

---

## 九、采样策略

### 9.1 采样率配置

```yaml
# 开发环境（全量采集）
management:
  tracing:
    sampling:
      probability: 1.0    # 100% 采样

# 生产环境（建议按量采样）
management:
  tracing:
    sampling:
      probability: 0.1    # 10% 采样，减少存储压力
```

### 9.2 采样决策流程

```
请求到达
    │
    ▼
生成 TraceId
    │
    ▼
根据 sampling.probability 决定是否采样
    │
    ├── 采样 (sampled=true)
    │     ├── traceparent 中 traceFlags = 01
    │     ├── 创建完整 Span（含 tags、annotations）
    │     └── Span 结束 → 上报至 Zipkin
    │
    └── 不采样 (sampled=false)
          ├── traceparent 中 traceFlags = 00
          ├── 创建 NoopSpan（不记录任何数据）
          ├── traceparent 仍会透传（保持链路完整性）
          └── 不消耗存储，但 TraceId 仍可在日志中检索
```

> **关键点**：即使不采样，`traceparent` Header 仍会在服务间透传，确保日志中的 TraceId 始终可追踪。

---

## 十、与日志系统的集成

### 10.1 MDC 自动注入

Spring Boot 自动配置会将 TraceId 和 SpanId 注入 SLF4J 的 MDC：

```
日志输出示例：

2024-07-15 10:30:00.123 [http-nio-8085-exec-1] [a1b2c3d4e5f67890abcdef1234567890,d4e5f67890123456] INFO  ... - 查询订单成功
                          │                   │                                    │
                          │                   │                                    └── MDC 中的 TraceId 和 SpanId
                          │                   └── 线程名
                          └── 时间戳
```

### 10.2 logback-spring.xml 配置示例

```xml
<!-- 在日志 Pattern 中包含 TraceId 和 SpanId -->
<property name="LOG_PATTERN"
    value="%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] [%X{traceId:-},%X{spanId:-}] %-5level %logger{36} - %msg%n"/>
```

---

## 十一、常见问题排查

### 11.1 Zipkin UI 中看不到链路数据

```
排查步骤：
1. 确认 Zipkin 容器运行中：docker ps | grep zipkin
2. 确认健康检查：curl http://localhost:9411/health
3. 确认 MySQL zipkin 数据库已创建
4. 确认各服务引入了 micrometer-tracing-bridge-brave 依赖
5. 确认 Nacos 配置中 spring.zipkin.base-url 正确
6. 检查服务日志中是否有 Zipkin 连接错误
7. 确认采样率不是 0
```

### 11.2 链路断开（TraceId 不一致）

```
常见原因：
1. Feign 调用未引入 spring-cloud-starter-openfeign
2. 自定义 RestTemplate 未注入 TracingClientHttpRequestInterceptor
3. 异步线程未使用 LazyTraceExecutor 包装
4. 消息队列（MQ）场景需手动透传 TraceId
```

### 11.3 Span 上报失败

```
常见原因：
1. Zipkin Server 不可达（网络隔离、防火墙）
2. spring.zipkin.base-url 配置错误
3. Zipkin MySQL 连接失败（数据库不存在、密码错误）
4. Span 数据过大（需调整 spring.zipkin.message-max-bytes）
```

---

## 十二、关键注意事项

1. **Spring Cloud Sleuth 已废弃**：本项目使用 Micrometer Tracing + Brave 替代，引入依赖时注意不要混用
2. **Zipkin 存储**：Docker 部署使用 MySQL 持久化，需提前在 MySQL 中创建 `zipkin` 数据库
3. **采样率**：开发环境建议 `1.0`（全量），生产环境建议 `0.1`（10%）以控制存储成本
4. **自动配置为主**：项目完全依赖 Spring Boot 自动配置，无需手动编码操作 Tracer/Span
5. **启动顺序**：MySQL → Zipkin → 各业务微服务，Zipkin 依赖 MySQL 的健康检查
6. **W3C 标准**：TraceId 透传遵循 W3C Trace Context 标准，使用 `traceparent` Header
7. **性能开销**：链路追踪对性能有轻微影响（约 1-3%），生产环境建议降低采样率
8. **数据清理**：Zipkin 不会自动清理历史数据，需定期清理 MySQL 中的 `zipkin_spans` 表或配置 TTL
