# Monitor 监控执行流程详解

> Spring Boot Admin 3.2.3 | Monitor 端口：9090 | Zipkin 端口：9411

---

## 一、角色定位

项目采用 **Spring Boot Admin + Micrometer Tracing + Zipkin** 的完整监控方案：

| 组件 | 端口 | 职责 |
|------|------|------|
| **Spring Boot Admin Server** | 9090 | 统一监控看板，自动发现服务 |
| **Spring Boot Admin Client** | (各服务) | 上报健康状态、日志、指标 |
| **Micrometer Tracing (Brave)** | — | 链路追踪数据采集 |
| **Zipkin Server** | 9411 | 链路追踪数据存储与查询 |

---

## 二、整体架构

```
┌─────────────────────┐     ┌─────────────────────┐
│  SBA Server (9090)  │     │  Zipkin Server(9411)│
│  监控看板 + 告警    │     │  链路追踪查询       │
└──────────┬──────────┘     └──────────┬──────────┘
           │                           │
           │ ① Nacos 服务发现           │ ② HTTP 上报 Span
           │                           │
┌──────────┴───────────────────────────┴──────────┐
│                   Nacos Server                   │
│              服务注册 & 健康状态                  │
└──────────┬──────────────────────────────────────┘
           │
┌──────────┴──────────────────────────────────────┐
│       6 个微服务 (SBA Client + Actuator)         │
│  gateway / auth / user / goods / order / ai     │
│  每个服务暴露所有 Actuator 端点                   │
└─────────────────────────────────────────────────┘
```

---

## 三、服务注册与发现流程

```mermaid
sequenceDiagram
    participant Service as 微服务
    participant Nacos as Nacos
    participant Admin as SBA Server(9090)
    participant Zipkin as Zipkin(9411)

    Service->>Nacos: 注册服务实例
    Service->>Admin: 通过 Nacos 自动发现 Admin Server
    Admin->>Nacos: 查询所有服务实例
    Nacos-->>Admin: 返回服务列表
    Admin->>Service: HTTP GET /actuator/health
    Service-->>Admin: {"status": "UP"}
    Admin->>Admin: 更新 Dashboard 状态
    
    loop 每 10 秒
        Admin->>Service: 轮询健康状态
        Service-->>Admin: 返回健康数据
    end
    
    Service->>Zipkin: HTTP POST /api/v2/spans
    Note over Service,Zipkin: 上报链路追踪 Span 数据
```

---

## 四、各服务上报的监控数据

### 4.1 共享配置（datasource-config.yml）

```yaml
# Zipkin 地址
spring.zipkin.base-url: http://127.0.0.1:9411

# Actuator 端点暴露
management:
  endpoints.web.exposure.include: '*'
  endpoint.health.show-details: always

# Admin Client 注册
spring.boot.admin.client:
  url: http://127.0.0.1:9090
  instance.prefer-ip: true
```

### 4.2 各服务本地配置（application.yml）

```yaml
# 日志文件路径（Admin 日志查看功能）
logging.file.name: ./logs/service-user.log

# Actuator 端点
management:
  endpoints.web.exposure.include: '*'
  endpoint:
    health.show-details: always
    logfile.external-file: ${logging.file.name}
```

---

## 五、Admin Server 配置

### 5.1 Monitor 专属配置（spring-cloud-framework-monitor.yml）

```yaml
spring.boot.admin:
  context-path: /
  monitor:
    period: 10000              # 健康检查间隔 10 秒
    status-lifetime: 10000     # 状态缓存 10 秒
    info-lifetime: 10000       # 信息缓存 10 秒
  notify:
    mail:
      enabled: false           # 邮件通知（按需开启）
```

### 5.2 Admin Server 启动流程

```mermaid
flowchart TD
    A[MonitorApplication 启动] --> B[@EnableAdminServer]
    B --> C[@EnableDiscoveryClient]
    C --> D[通过 Nacos 发现所有服务]
    D --> E[InstanceDiscoveryListener]
    E --> F[遍历服务实例]
    F --> G[注册到 Admin Server]
    G --> H[开始轮询健康状态]
    H --> I[Web Dashboard 可查看]
```

---

## 六、链路追踪（Zipkin）流程

### 6.1 Span 采集与上报

```mermaid
sequenceDiagram
    participant Client as 客户端
    participant GW as Gateway
    participant ServiceA as Service A
    participant ServiceB as Service B
    participant Zipkin as Zipkin Server

    Client->>GW: 请求（含 TraceId）
    GW->>GW: Micrometer 创建 Root Span
    GW->>Zipkin: 上报 Span（异步）
    GW->>ServiceA: 转发（Header 传递 TraceId/SpanId）
    ServiceA->>ServiceA: 创建子 Span
    ServiceA->>Zipkin: 上报 Span
    ServiceA->>ServiceB: Feign 调用（传递 TraceId/SpanId）
    ServiceB->>ServiceB: 创建子 Span
    ServiceB->>Zipkin: 上报 Span
    ServiceB-->>ServiceA: 响应
    ServiceA-->>GW: 响应
    GW-->>Client: 响应
```

### 6.2 链路追踪依赖

每个服务引入以下依赖：
```xml
<dependency>
    <groupId>io.micrometer</groupId>
    <artifactId>micrometer-tracing-bridge-brave</artifactId>
</dependency>
<dependency>
    <groupId>io.zipkin.reporter2</groupId>
    <artifactId>zipkin-reporter-brave</artifactId>
</dependency>
```

---

## 七、Gateway 白名单保护

Gateway 的 `AuthGlobalFilter` 将 `/actuator/**` 加入白名单，确保 SBA Server 能访问各服务的监控端点：

```java
private List<String> whitelistPaths = List.of(
    "/actuator/**",    // ← 监控端点放行
    // ... 其他白名单
);
```

---

## 八、Docker 部署

### 8.1 Zipkin

```yaml
zipkin:
  image: openzipkin/zipkin:2.24
  ports: ["9411:9411"]
  environment:
    STORAGE_TYPE: mysql            # 使用 MySQL 存储
    MYSQL_HOST: mysql
    MYSQL_USER: root
    MYSQL_PASS: root123
    MYSQL_DB: zipkin
  depends_on:
    mysql:
      condition: service_healthy
```

### 8.2 Monitor

Monitor 服务不使用 Docker 部署，以 Spring Boot 应用方式启动。

---

## 九、关键注意事项

1. **Actuator 安全**：生产环境不应暴露全部端点，应通过 Spring Security 保护
2. **链路采样率**：`sleuth.sampler.probability` 开发环境设为 1.0（全量），生产环境建议 0.1
3. **Zipkin 存储**：使用 MySQL 存储，需提前创建 `zipkin` 数据库
4. **健康检查**：Admin Server 每 10 秒轮询一次，可根据需要调整
5. **日志查看**：Admin 通过 `logfile` 端点在线查看各服务日志
