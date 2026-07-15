# Nacos 执行流程详解

> Nacos 版本：2.3.2 | Spring Cloud Alibaba：2023.0.1.0

---

## 一、角色定位

Nacos 在本项目中同时承担两大核心职责：

| 角色 | 说明 |
|------|------|
| **服务注册与发现** | 所有微服务启动时向 Nacos 注册，服务间通过 Nacos 发现彼此 |
| **配置中心** | 集中管理所有微服务的配置，支持动态刷新，无需重启应用 |

---

## 二、整体架构

```
                          ┌──────────────────────┐
                          │   Nacos Server 2.3.2  │
                          │  (Docker / standalone)│
                          │  端口：8848/9848/9849 │
                          └──────┬───────────────┘
                                 │
          ┌──────────────────────┼──────────────────────┐
          │                      │                      │
    ① 服务注册            ② 配置拉取              ③ 配置热刷新 + 检测
          │                      │                      │
  ┌───────┴───────┐    ┌────────┴────────┐    ┌────────┴────────┐
  │ 7 个微服务    │    │ 9 个配置文件    │    │ NacosConfig-    │
  │ 启动时注册    │    │ (config/nacos/) │    │ Logger 监听变更  │
  └───────────────┘    └─────────────────┘    │ + 日志输出验证   │
                                              └─────────────────┘
```

---

## 三、服务注册流程

### 3.1 时序图

```mermaid
sequenceDiagram
    participant App as 微服务启动类
    participant SC as Spring Context
    participant NacosDiscovery as Nacos Discovery Client
    participant Nacos as Nacos Server

    App->>SC: @EnableDiscoveryClient
    SC->>NacosDiscovery: 初始化 Discovery Client
    NacosDiscovery->>NacosDiscovery: 读取 bootstrap.yml
    Note over NacosDiscovery: server-addr, namespace, group, username, password
    NacosDiscovery->>Nacos: POST /nacos/v1/ns/instance
    Note over NacosDiscovery,Nacos: 注册服务实例（IP+Port+Metadata）
    Nacos->>Nacos: 存入 dev 命名空间
    Nacos-->>NacosDiscovery: 注册成功
    NacosDiscovery->>NacosDiscovery: 启动心跳线程（5秒间隔）
    loop 每 5 秒
        NacosDiscovery->>Nacos: PUT /nacos/v1/ns/instance/beat
        Nacos-->>NacosDiscovery: 心跳确认
    end
```

### 3.2 关键代码位置

| 文件 | 说明 |
|------|------|
| `spring-cloud-framework-gateway/.../GatewayApplication.java` | `@EnableDiscoveryClient` 启用服务发现 |
| `spring-cloud-framework-auth/.../AuthApplication.java` | 同上 |
| `spring-cloud-framework-service-user/.../UserServiceApplication.java` | 同上 |
| `spring-cloud-framework-service-goods/.../GoodsServiceApplication.java` | 同上 |
| `spring-cloud-framework-service-order/.../OrderServiceApplication.java` | 同上 |
| `spring-cloud-framework-service-ai/.../AiServiceApplication.java` | 同上 |
| `spring-cloud-framework-monitor/.../MonitorApplication.java` | 同上 |

### 3.3 注册关键参数

所有服务的 `bootstrap.yml` 中统一配置：

```yaml
spring:
  application:
    name: spring-cloud-framework-service-user  # 服务名（唯一标识）
  cloud:
    nacos:
      discovery:
        server-addr: ${NACOS_ADDR:127.0.0.1:8848}  # Nacos 地址
        namespace: ${NACOS_NAMESPACE:dev}            # 命名空间
        group: DEFAULT_GROUP                         # 分组
        username: ${NACOS_USERNAME:nacos}             # 用户名
        password: ${NACOS_PASSWORD:nacos}             # 密码
```

### 3.4 注册的服务列表

| 服务名 | 端口 | 说明 |
|--------|------|------|
| `spring-cloud-framework-gateway` | 8080 | API 网关 |
| `spring-cloud-framework-auth` | 8081 | 认证服务 |
| `spring-cloud-framework-service-user` | 8082 | 用户服务 |
| `spring-cloud-framework-service-goods` | 8084 | 商品服务 |
| `spring-cloud-framework-service-order` | 8085 | 订单服务 |
| `spring-cloud-framework-service-ai` | 8086 | AI 服务 |
| `spring-cloud-framework-monitor` | 9090 | 监控服务 |

---

## 四、配置中心流程

### 4.1 配置加载时序图

```mermaid
sequenceDiagram
    participant App as 微服务
    participant Bootstrap as Bootstrap Context
    participant NacosConfig as Nacos Config Client
    participant Nacos as Nacos Server
    participant AppCtx as Application Context
    participant Logger as NacosConfigLogger

    App->>Bootstrap: 启动，加载 bootstrap.yml
    Bootstrap->>NacosConfig: 初始化 Config Client
    Note over NacosConfig: server-addr, namespace, group, username, password
    
    NacosConfig->>Nacos: 拉取 shared-configs
    Nacos-->>NacosConfig: common-config.yml
    Nacos-->>NacosConfig: datasource-config.yml
    
    NacosConfig->>Nacos: 拉取服务专属配置
    Nacos-->>NacosConfig: ${spring.application.name}.yml
    
    NacosConfig->>Bootstrap: 配置合并，注入 Environment
    Bootstrap->>AppCtx: 启动 Application Context
    AppCtx->>Logger: ApplicationReadyEvent
    Logger->>Logger: 打印所有 Nacos 配置
    Note over Logger: "应用启动完成，Nacos 配置加载情况"
    
    AppCtx->>NacosConfig: 注册配置监听器
    NacosConfig->>Nacos: 长轮询（Long Polling）
    loop 长轮询监听
        Nacos-->>NacosConfig: 配置变更通知
        NacosConfig->>AppCtx: 触发 EnvironmentChangeEvent
        AppCtx->>Logger: @EventListener
        Logger->>Logger: 打印变更的 key 和新值
        Note over Logger: "Nacos 配置变更检测到，以下 key 已更新"
    end
```

### 4.2 配置加载优先级

```
bootstrap.yml 本地配置
    │
    ▼
Nacos shared-configs（共享配置，多服务共用）
    ├── common-config.yml      ← JWT、Feign、Sentinel、Redis、业务开关
    └── datasource-config.yml  ← MySQL、Redis、Zipkin、Admin Client
    │
    ▼
Nacos 服务专属配置（仅本服务使用）
    └── ${spring.application.name}.yml
    │
    ▼
application.yml 本地配置（最低优先级，仅含端口、日志路径）
```

### 4.3 配置文件的差异

| 服务类型 | shared-configs 引用 |
|----------|-------------------|
| 有数据库操作（user/goods/order/ai） | `common-config.yml` + `datasource-config.yml` |
| 无数据库操作（gateway/auth/monitor） | 仅 `common-config.yml` |

### 4.4 配置热刷新机制（深入解析）

配置热刷新是 Nacos 作为配置中心的核心能力。本节从**配置声明 → 底层原理 → 事件流转 → 代码实现 → 局限性**五个层次深入分析。

---

#### 4.4.1 热刷新配置声明

热刷新的入口有两处，分别控制不同粒度的配置刷新行为：

**① 全局开关：`refresh-enabled: true`**

```yaml
# 每个服务的 bootstrap.yml
spring:
  cloud:
    nacos:
      config:
        refresh-enabled: true   # 开启本服务专属配置的热刷新
```

**② 共享配置开关：`refresh: true`**

```yaml
# 每个服务的 bootstrap.yml
spring:
  cloud:
    nacos:
      config:
        shared-configs:
          - data-id: common-config.yml
            group: DEFAULT_GROUP
            refresh: true          # 共享配置也支持热刷新
          - data-id: datasource-config.yml
            group: DEFAULT_GROUP
            refresh: true
```

**两者的关系**：

```
refresh-enabled: true（全局开关）
    ├── 服务专属配置：${spring.application.name}.yml → 自动热刷新
    └── 共享配置：shared-configs → 需要每个 data-id 单独声明 refresh: true
```

若 `refresh-enabled: false`，则整个 Nacos Config 客户端都不会注册配置变更监听器，所有配置变为"仅启动时加载"。

---

#### 4.4.2 底层原理：Nacos 长轮询 + Spring Cloud 事件驱动

```mermaid
sequenceDiagram
    participant NacosServer as Nacos Server
    participant NacosClient as Nacos Config Client
    participant Env as Spring Environment
    participant RefreshScope as RefreshScope
    participant AppBean as @RefreshScope Bean

    Note over NacosClient: 启动阶段：注册监听器
    NacosClient->>NacosServer: GET /v1/cs/configs/listener
    Note over NacosClient,NacosServer: Long Polling（长轮询，30s 超时）
    
    loop 长轮询监听
        NacosServer-->>NacosClient: 配置无变化，返回空（hold 30s 后超时）
        NacosClient->>NacosServer: 重新发起长轮询请求
    end

    Note over NacosServer: 管理员修改配置并发布
    NacosServer-->>NacosClient: 返回变更的 dataId（不等超时，立即返回）
    
    NacosClient->>NacosClient: 拉取最新配置内容
    NacosClient->>NacosClient: MD5 校验，确认内容确实变更
    
    NacosClient->>Env: 更新 PropertySource 中的 key-value
    Note over Env: Environment 中的属性值已更新
    
    NacosClient->>Env: 发布 EnvironmentChangeEvent
    Note over Env: 包含变更的 key 集合
    
    Env->>RefreshScope: refreshAll() 销毁 @RefreshScope Bean 缓存
    Note over RefreshScope: 下次访问时重新创建 Bean，注入新值
    
    Env->>AppBean: 下次调用时，Bean 使用新配置值初始化
    Note over AppBean: 此时才真正拿到新配置
```

**长轮询 vs 短轮询 vs WebSocket**：

| 机制 | 描述 | 本项目使用 |
|------|------|-----------|
| 短轮询 | 定时请求，无变化也返回，浪费带宽 | ❌ |
| 长轮询 | 发起请求，服务端 hold 直到有变化或超时 | ✅ Nacos 默认 |
| WebSocket | 双向通道，实时推送 | ❌ Nacos 2.x 的 gRPC 本质是长轮询 |

---

#### 4.4.3 项目中的检测机制实现：`NacosConfigLogger`

**文件**：`spring-cloud-framework-common/common-core/src/main/java/com/framework/common/core/config/NacosConfigLogger.java`

这是本项目**内建的 Nacos 配置变更检测与日志输出机制**，由 `@Component` 自动装配到所有微服务，承担**可观测性**职责。开发者无需额外配置即可在日志中看到配置变更。

**核心能力：两个监听点**：

```java
@Component
public class NacosConfigLogger implements ApplicationListener<ApplicationReadyEvent> {

    // ① 启动完成后打印全部配置
    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        printConfigSnapshot("应用启动完成，Nacos 配置加载情况");
    }

    // ② 配置变更时打印变更项（核心检测机制）
    @EventListener
    public void onEnvironmentChange(EnvironmentChangeEvent event) {
        Set<String> changedKeys = event.getKeys();
        // 遍历变更的 key，从 Environment 中读取新值并打印
        for (String key : changedKeys) {
            String value = environment.getProperty(key);
            log.info("key={}, value={}", key, value);
        }
    }
}
```

**关键点分析**：

| 监听的事件 | 触发时机 | 用途 |
|-----------|---------|------|
| `ApplicationReadyEvent` | 所有 Bean 初始化完成，应用就绪 | 确认启动时加载了哪些 Nacos 配置 |
| `EnvironmentChangeEvent` | Nacos 客户端检测到配置变更并更新 Environment 后 | **检测机制核心**：实时看到哪些 key 被刷新了，新值是什么 |

**`printConfigSnapshot` 的过滤逻辑**（`isInternalKey` 方法）：

```
打印的 key：业务配置、自定义配置（如 app.business.*、security.jwt.*）
过滤的 key：java.*、spring.*、server.*、management.*、logging.*、mybatis-plus.*、feign.*、ribbon.*...
```

过滤 80+ 种内部属性前缀，确保日志只输出业务相关的配置项，避免日志爆炸。

**实际日志输出示例**：

场景一：应用启动完成时，日志输出：

```
╔══════════════════════════════════════════════════════════════════════════════╗
║  应用启动完成，Nacos 配置加载情况
╠══════════════════════════════════════════════════════════════════════════════╣
║  app.business.enable-cache                 = true
║  security.jwt.access-token-expire          = 7200
║  security.jwt.refresh-token-expire         = 604800
║  security.jwt.secret                       = framework-jwt-secret-key-2024...
║  spring.cloud.openfeign.client.config...   = 5000
║  ...
╠══════════════════════════════════════════════════════════════════════════════╣
║  共 12 项配置
╚══════════════════════════════════════════════════════════════════════════════╝
```

场景二：在 Nacos 控制台修改 `common-config.yml` 中的 `app.business.enable-cache` 从 `true` 改为 `false` 并发布后，日志立即输出：

```
╔══════════════════════════════════════════════════════════════════════════════╗
║  Nacos 配置变更检测到，以下 key 已更新：
╠══════════════════════════════════════════════════════════════════════════════╣
║  app.business.enable-cache                 = false
╠══════════════════════════════════════════════════════════════════════════════╣
║  共 1 项配置发生变更
╚══════════════════════════════════════════════════════════════════════════════╝
```

> **提示**：通过观察日志中 `NacosConfigLogger` 输出的带框线日志，可以**即时验证** Nacos 配置变更是否被各微服务感知到，无需调用接口或查看数据库。

---

#### 4.4.4 9 个配置文件 —— 逐项对照：哪些可实时刷新、哪些不行

在 Nacos 控制台修改配置后，**日志一定会打印变更**（`NacosConfigLogger` 检测到 `EnvironmentChangeEvent`），但**业务是否真正使用新值**取决于配置在代码中的读取方式。下文按 9 个配置文件逐一分析，每个配置项标注：

- ✅ **实时生效**：修改 Nacos 后无需重启，业务立即或下次调用时使用新值
- ⚠️ **部分生效**：Environment 已更新，但需特定条件才会生效
- ❌ **不生效**：修改后必须重启服务
- 🔴 **未消费**：Nacos 中定义了但代码中未读取，修改无任何效果

---

##### 4.4.4.1 `common-config.yml`（共享配置，7 个服务全部引用）

| 配置项 | 状态 | 代码读取方式 | 原因 |
|--------|:--:|-------------|------|
| `security.jwt.secret` | ❌ | `JwtUtil` 通过 `@ConfigurationProperties(prefix="security.jwt")` 绑定，**无 @RefreshScope** | 密钥仅启动时加载，类注释明确写"不加 @RefreshScope"。密钥变更会导致所有已签发 Token 失效 |
| `security.jwt.access-token-expire` | ❌ | 同上，与密钥绑定在同一个 `JwtUtil` Bean 中 | 仅启动时加载 |
| `security.jwt.refresh-token-expire` | ❌ | 同上 | 仅启动时加载 |
| `spring.cloud.openfeign.client.config.default.*` | ✅ | Spring Cloud OpenFeign 框架内置，每次创建 Feign Client 时从 Environment 读取 | 下次 Feign 调用生效，Nacos 配置注释写"可加 @RefreshScope 动态调整" |
| `spring.cloud.openfeign.compression.*` | ✅ | 同上，OpenFeign 框架内置 | 下次 Feign 调用生效 |
| `spring.cloud.sentinel.transport.dashboard` | ✅ | Sentinel 框架内置监听器，自动感知 Environment 变化 | 实时生效 |
| `spring.cloud.sentinel.datasource.ds.nacos.*` | ✅ | Sentinel 框架内置，用于 Sentinel 规则持久化到 Nacos | 实时生效 |
| `spring.data.redis.*` | ❌ | `LettuceConnectionFactory` 在启动时创建，由 Spring Boot 自动配置绑定 | Redis 连接池不支持热切换，Nacos 配置注释写"不加 @RefreshScope" |
| `app.business.switches.*` | 🔴 | **代码中未读取**。搜索 `enable-captcha`、`enable-register` 全项目零匹配 | Nacos 中定义了但没有任何 Java 代码消费，修改无效 |
| `app.business.rate-limit.*` | 🔴 | **代码中未读取** | 同上 |
| `app.business.params.login-fail-max-count` | 🔴 | **代码中未读取**。`AuthController` 使用的是硬编码常量 `MAX_LOGIN_FAIL_COUNT = 5` | 同上 |
| `app.business.params.login-lock-minutes` | 🔴 | **代码中未读取**。`AuthController` 使用的是硬编码常量 `LOCK_DURATION_MINUTES = 30` | 同上 |

**核心代码证据 —— `JwtUtil`（唯一使用 `@ConfigurationProperties` 的自定义类）**：

```java
// spring-cloud-framework-common/common-security/.../JwtUtil.java

/**
 * JWT 工具类，提供 Token 生成、解析、校验功能。
 *
 * <p>作为 Spring Bean 注入，从 Nacos 配置中心读取 JWT 密钥（仅启动时加载，不加 @RefreshScope）。
 */
@Slf4j
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "security.jwt")   // ← 绑定配置，但...
// 注意：此处没有 @RefreshScope！                          ← 没有热刷新，这是有意为之
public class JwtUtil {

    /** JWT 密钥（仅启动时加载，不加 @RefreshScope） */
    private String secret;              // ← 启动后不再变化

    private long accessTokenExpire = 7200;      // ← 启动后不再变化
    private long refreshTokenExpire = 604800;   // ← 启动后不再变化
}
```

> **注意**：`app.business.*` 在文档早期版本中被标注为"可实时刷新"，但经代码审查确认，这些配置在 Nacos 中定义了却**未被任何 Java 代码读取**，属于"占位配置"。如需使其生效，需在代码中通过 `Environment.getProperty()` 或 `@ConfigurationProperties` 绑定后读取。

---

##### 4.4.4.2 `datasource-config.yml`（共享配置，user/goods/order/ai 四个服务引用）

| 配置项 | 状态 | 代码读取方式 | 原因 |
|--------|:--:|-------------|------|
| `spring.datasource.url` | ❌ | Spring Boot `DataSourceAutoConfiguration` + Druid `DruidDataSourceWrapper` 自动配置，**无 @RefreshScope** | Druid 连接池不支持热切换，Nacos 配置注释写"不加 @RefreshScope，仅启动时加载" |
| `spring.datasource.username` | ❌ | 同上 | 同上 |
| `spring.datasource.password` | ❌ | 同上 | 同上 |
| `spring.datasource.druid.*`（连接池参数） | ❌ | 同上，Druid 自动配置 | 连接池参数在 DataSource 初始化时一次性设置 |
| `spring.data.redis.*` | ❌ | `LettuceConnectionFactory` 自动配置，**无 @RefreshScope** | 与 `common-config.yml` 中的 Redis 配置重复定义（两个文件都有 Redis 配置），以加载顺序靠后者为准 |
| `spring.zipkin.base-url` | ❌ | Spring Cloud Sleuth/Zipkin 自动配置，启动时初始化 Reporter | Zipkin 上报地址在启动时绑定，运行时不可切换 |
| `management.endpoints.web.exposure.include` | ❌ | Spring Boot Actuator 自动配置，启动时注册端点 | 端点注册在启动时完成，运行时无法新增/移除端点 |
| `management.endpoint.health.show-details` | ❌ | Actuator 自动配置 | 同上 |
| `spring.boot.admin.client.url` | ❌ | Spring Boot Admin Client 自动配置，启动时注册到 Admin Server | 注册在启动时完成 |
| `spring.boot.admin.client.instance.prefer-ip` | ❌ | 同上 | 同上 |

> **注意**：`common-config.yml` 和 `datasource-config.yml` **都定义了 `spring.data.redis.*`**，存在重复。实际生效值取决于 bootstrap.yml 中 `shared-configs` 的排列顺序（后加载的覆盖先加载的）。

---

##### 4.4.4.3 `spring-cloud-framework-auth.yml`（Auth 服务专属）

| 配置项 | 状态 | 代码读取方式 | 原因 |
|--------|:--:|-------------|------|
| `app.auth.login-fail-max-count` | 🔴 | **代码中未读取**。`AuthController` 硬编码 `private static final int MAX_LOGIN_FAIL_COUNT = 5` | Nacos 中配置了但代码用的是硬编码常量 |
| `app.auth.login-lock-minutes` | 🔴 | **代码中未读取**。`AuthController` 硬编码 `private static final long LOCK_DURATION_MINUTES = 30` | 同上 |
| `app.auth.captcha-enabled` | 🔴 | **代码中未读取**。全项目搜索 `captcha-enabled` / `captchaEnabled` 零匹配 | 同上 |

**代码证据 —— `AuthController`**：

```java
// spring-cloud-framework-auth/.../AuthController.java

private static final int MAX_LOGIN_FAIL_COUNT = 5;       // ← 硬编码，不从 Nacos 读取
private static final long LOCK_DURATION_MINUTES = 30;    // ← 硬编码，不从 Nacos 读取
```

**改造方案**：若需让这些配置生效，将硬编码常量改为从 `Environment` 读取：

```java
// 改造示例（不是当前代码，仅供参考）
@Value("${app.auth.login-fail-max-count:5}")
private int maxLoginFailCount;

@Value("${app.auth.login-lock-minutes:30}")
private long lockDurationMinutes;
```

使用 `@Value` 后，修改 Nacos 配置即可实时生效（`@Value` 在 `EnvironmentChangeEvent` 后会刷新）。

---

##### 4.4.4.4 `spring-cloud-framework-gateway.yml`（Gateway 服务专属）

| 配置项 | 状态 | 代码读取方式 | 原因 |
|--------|:--:|-------------|------|
| `spring.cloud.gateway.discovery.locator.*` | ❌ | Spring Cloud Gateway 自动配置，启动时初始化服务发现定位器 | 启动时一次性加载 |
| `spring.cloud.gateway.routes` | ✅ | Spring Cloud Gateway 内置路由定义，支持通过 `POST /actuator/gateway/refresh` 动态刷新 | 调用 Actuator 端点后下次路由匹配生效 |
| `gateway.dynamic.whitelist-paths` | 🔴 | **代码中未读取**。`AuthGlobalFilter` 硬编码白名单 `List.of("/auth/login", ...)` | Nacos 中配置了但代码用的是硬编码列表 |
| `gateway.dynamic.rate-limit-rules` | 🔴 | **代码中未读取**。全项目搜索 `rate-limit-rules` / `rateLimitRules` 零匹配 | Nacos 中配置了但无任何代码消费 |

**代码证据 —— `AuthGlobalFilter`**：

```java
// spring-cloud-framework-gateway/.../AuthGlobalFilter.java

@Getter
@Setter
private List<String> whitelistPaths = List.of(    // ← 硬编码，不从 Nacos 读取
        "/auth/login",
        "/auth/logout",
        "/auth/refresh",
        "/v3/api-docs/**",
        "/doc.html",
        "/webjars/**",
        "/favicon.ico",
        "/actuator/**"
);
```

**改造方案**：若需让白名单从 Nacos 动态读取：

```java
// 改造示例（不是当前代码，仅供参考）
@ConfigurationProperties(prefix = "gateway.dynamic")
@Component
@RefreshScope                          // ← 加这个即可热刷新
public class GatewayDynamicConfig {
    private List<String> whitelistPaths;
    private Map<String, Integer> rateLimitRules;
}
```

---

##### 4.4.4.5 `spring-cloud-framework-monitor.yml`（Monitor 服务专属）

| 配置项 | 状态 | 代码读取方式 | 原因 |
|--------|:--:|-------------|------|
| `spring.boot.admin.context-path` | ❌ | Spring Boot Admin Server 自动配置，启动时绑定 | Admin Server 上下文路径在启动时确定 |
| `spring.boot.admin.monitor.*` | ❌ | 同上，Admin Server 框架内部读取 | 监控周期等参数在启动时初始化 |
| `spring.boot.admin.notify.mail.*` | ❌ | 同上 | 邮件通知配置在启动时初始化 |

> Monitor 服务只有一个启动类 `MonitorApplication`，没有任何自定义配置绑定代码，所有 `spring.boot.admin.*` 配置均由 Spring Boot Admin Server 框架在启动时一次性读取。

---

##### 4.4.4.6 `spring-cloud-framework-service-user.yml`（User 服务专属）

| 配置项 | 状态 | 代码读取方式 | 原因 |
|--------|:--:|-------------|------|
| `spring.datasource.url` | ❌ | Spring Boot + Druid 自动配置，**无 @RefreshScope** | Druid 连接池不支持热切换，仅启动时加载 |
| `spring.datasource.username` | ❌ | 同上 | 同上 |
| `spring.datasource.password` | ❌ | 同上 | 同上 |
| `mybatis-plus.configuration.*` | ❌ | MyBatis-Plus `MybatisPlusAutoConfiguration` 自动配置，`SqlSessionFactory` 启动时一次性构建 | MyBatis 框架限制，不支持运行时重建 |
| `mybatis-plus.global-config.db-config.*` | ❌ | 同上 | 同上 |

> 注意：此处的 `spring.datasource.*` 会**覆盖** `datasource-config.yml` 中的同名配置（后加载的服务专属配置优先级更高），但覆盖仅在启动时生效一次。

---

##### 4.4.4.7 `spring-cloud-framework-service-goods.yml`（Goods 服务专属）

| 配置项 | 状态 | 代码读取方式 | 原因 |
|--------|:--:|-------------|------|
| `spring.datasource.url` | ❌ | Spring Boot + Druid 自动配置，**无 @RefreshScope** | 仅启动时加载 |
| `spring.datasource.username` | ❌ | 同上 | 同上 |
| `spring.datasource.password` | ❌ | 同上 | 同上 |
| `mybatis-plus.configuration.*` | ❌ | MyBatis-Plus 自动配置 | 同上 |
| `mybatis-plus.global-config.db-config.*` | ❌ | 同上 | 同上 |
| `spring.cache.type` | ❌ | Spring Boot Cache 自动配置，启动时确定缓存类型 | 缓存类型在启动时初始化 |
| `spring.cache.redis.time-to-live` | 🔴 | **被覆盖**。`CacheConfig` 硬编码 `Duration.ofHours(2)`，**完全覆盖了** Nacos 中的配置值 | Nacos 中配置了但代码中硬编码覆盖 |
| `spring.cache.redis.cache-null-values` | 🔴 | **被覆盖**。`CacheConfig` 硬编码 `disableCachingNullValues()`，覆盖了 Nacos 配置 | 同上 |

**代码证据 —— `CacheConfig`**：

```java
// spring-cloud-framework-service-goods/.../CacheConfig.java

@Bean
public RedisCacheManager cacheManager(...) {
    RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofHours(2))          // ← 硬编码 2 小时，忽略 Nacos 配置
            .disableCachingNullValues();             // ← 硬编码禁用，忽略 Nacos 配置
    // ...
}
```

---

##### 4.4.4.8 `spring-cloud-framework-service-order.yml`（Order 服务专属）

| 配置项 | 状态 | 代码读取方式 | 原因 |
|--------|:--:|-------------|------|
| `spring.datasource.url` | ❌ | Spring Boot + Druid 自动配置，**无 @RefreshScope** | 仅启动时加载 |
| `spring.datasource.username` | ❌ | 同上 | 同上 |
| `spring.datasource.password` | ❌ | 同上 | 同上 |
| `mybatis-plus.configuration.*` | ❌ | MyBatis-Plus 自动配置 | 同上 |
| `mybatis-plus.global-config.db-config.*` | ❌ | 同上 | 同上 |

---

##### 4.4.4.9 `spring-cloud-framework-service-ai.yml`（AI 服务专属）

| 配置项 | 状态 | 代码读取方式 | 原因 |
|--------|:--:|-------------|------|
| `spring.datasource.url` | ❌ | Spring Boot + Druid 自动配置，**无 @RefreshScope** | 仅启动时加载 |
| `spring.datasource.username` | ❌ | 同上 | 同上 |
| `spring.datasource.password` | ❌ | 同上 | 同上 |
| `spring.ai.dashscope.api-key` | ❌ | Spring AI Alibaba 框架自动配置（`DashscopeChatProperties`），**无 @RefreshScope** | API Key 在 `ChatClient` 初始化时绑定，框架未暴露热刷新接口 |
| `spring.ai.dashscope.chat.options.model` | ❌ | 同上，Spring AI Alibaba 框架内部绑定 | 模型名称在 ChatClient 创建时确定 |
| `spring.ai.dashscope.chat.options.temperature` | ❌ | 同上 | 同上 |
| `mybatis-plus.configuration.*` | ❌ | MyBatis-Plus 自动配置 | 仅启动时加载 |
| `mybatis-plus.global-config.db-config.*` | ❌ | 同上 | 同上 |

> 注意：AI 服务的 `AiChatController.callAiModel()` 当前是**占位实现**（TODO），返回硬编码字符串，并未真正调用 Spring AI 的 `ChatClient`。因此 DashScope 配置虽然在 Environment 中加载了，但实际 AI 调用链路未打通。

---

##### 4.4.4.10 汇总：9 个配置文件热刷新总览

```
┌──────────────────────────────────────────────────────────────────────────────┐
│                        9 个配置文件热刷新状态一览                               │
├────────────────────────────┬─────────────────────────────────────────────────┤
│ common-config.yml          │ JWT: ❌  Feign: ✅  Sentinel: ✅                 │
│ (7 个服务引用)              │ Redis: ❌  app.business.*: 🔴 未消费             │
├────────────────────────────┼─────────────────────────────────────────────────┤
│ datasource-config.yml      │ MySQL: ❌  Redis: ❌  Zipkin: ❌                 │
│ (4 个服务引用)              │ Actuator: ❌  Admin Client: ❌                   │
├────────────────────────────┼─────────────────────────────────────────────────┤
│ auth.yml                   │ 全部 🔴 未消费（AuthController 硬编码常量）       │
├────────────────────────────┼─────────────────────────────────────────────────┤
│ gateway.yml                │ routes: ✅(需Actuator)  whitelist/rate: 🔴 未消费 │
├────────────────────────────┼─────────────────────────────────────────────────┤
│ monitor.yml                │ 全部 ❌（Admin Server 启动时初始化）              │
├────────────────────────────┼─────────────────────────────────────────────────┤
│ service-user.yml           │ 全部 ❌（数据源 + MyBatis-Plus 仅启动时加载）     │
├────────────────────────────┼─────────────────────────────────────────────────┤
│ service-goods.yml          │ 全部 ❌ + spring.cache.*: 🔴 被硬编码覆盖         │
├────────────────────────────┼─────────────────────────────────────────────────┤
│ service-order.yml          │ 全部 ❌（数据源 + MyBatis-Plus 仅启动时加载）     │
├────────────────────────────┼─────────────────────────────────────────────────┤
│ service-ai.yml             │ 全部 ❌（数据源 + DashScope + MyBatis-Plus）      │
└────────────────────────────┴─────────────────────────────────────────────────┘

图例：✅ 实时生效  ❌ 需重启  🔴 Nacos定义了但代码未消费/被覆盖
```

**关键结论**：

1. **项目中唯一能通过 Nacos 实时生效的配置**：Feign 超时参数（`common-config.yml`）和 Sentinel 规则（`common-config.yml`），以及 Gateway 路由（需调用 Actuator 端点）
2. **项目中有 6 个配置键在 Nacos 中定义了但代码中未消费或被硬编码覆盖**：`app.business.*`（5个）、`app.auth.*`（3个）、`gateway.dynamic.*`（2个）、`spring.cache.redis.*`（2个），修改这些配置**完全无效**
3. **整个项目没有任何一个类同时使用 `@ConfigurationProperties` + `@RefreshScope`**，这是"几乎所有配置都不能热刷新"的根本原因

---

##### 4.4.4.11 如何让"不可刷新"的配置支持热刷新（按需改造）

| 配置项 | 改造方案 | 风险 | 建议 |
|--------|---------|------|------|
| **JWT 密钥/过期时间** | 给 `JwtUtil` 加 `@RefreshScope` | 密钥变更后旧 Token 全部失效，用户被迫重新登录 | **不建议**。应走灰度发布流程 |
| **MySQL 数据源** | 使用 Druid `restart()` 方法，监听 `EnvironmentChangeEvent` 手动重建连接池 | 连接池重建期间短暂不可用 | **不建议** |
| **Redis 连接** | 给 `LettuceConnectionFactory` 相关 Bean 加 `@RefreshScope` | 缓存连接重建瞬间无缓存可用 | **不建议** |
| **MyBatis-Plus** | 不支持热刷新 | SqlSessionFactory 重建成本极高 | **不建议** |
| **app.business.* / app.auth.*** | 将硬编码常量改为 `@Value` 注入或 `Environment.getProperty()` 读取 | 无风险 | **推荐改造**，改动小，改后即可实时生效 |
| **gateway.dynamic.whitelist-paths** | 创建 `@ConfigurationProperties` + `@RefreshScope` 的配置类，替换 `AuthGlobalFilter` 中的硬编码列表 | 白名单变更即时生效，无需重启 Gateway | **推荐改造** |
| **spring.cache.redis.*（Goods）** | 删除 `CacheConfig` 中的硬编码，改用 `@ConfigurationProperties` 绑定 Nacos 配置 | 无风险 | **推荐改造** |
| **日志级别** | 使用 Actuator 的 `POST /actuator/loggers/{name}` 端点 | 无风险，Spring Boot 官方支持 | **推荐**，与 Nacos 无关 |

---

##### 4.4.4.12 判断一个配置能否热刷新的通用规则

```
修改 Nacos 配置后：
    │
    ├── 日志中出现变更框线（NacosConfigLogger 检测到了）
    │       │
    │       ├── 该配置是通过 Environment.getProperty() 或 @Value 每次读取的
    │       │   → ✅ 实时生效
    │       │
    │       ├── 该配置绑定了 @ConfigurationProperties + @RefreshScope 的 Bean
    │       │   → ✅ Bean 下次被访问时生效
    │       │
    │       ├── 该配置绑定了 @ConfigurationProperties 但无 @RefreshScope 的 Bean
    │       │   → ❌ 不生效，Bean 持有启动时的旧值，必须重启
    │       │
    │       └── 该配置由框架（Druid/MyBatis/Admin）自动配置绑定
    │           → ❌ 框架在启动时一次性初始化，必须重启
    │
    └── 日志中未出现变更框线
            → ❌ 该配置可能不属于当前服务引用的 dataId，检查 bootstrap.yml
```

> **特别提醒**：如果日志中**出现了变更框线但业务未生效**，说明配置已被 Environment 接收，但业务代码使用的是启动时缓存的旧值。此时需要检查代码中是否使用了 `@ConfigurationProperties` 但缺少 `@RefreshScope`，或者是否使用了硬编码常量。

---

#### 4.4.5 `@RefreshScope` 的工作机制

虽然本项目当前没有主动使用 `@RefreshScope`，但这是理解热刷新的核心概念：

```
┌─────────────────────────────────────────────────────────────────┐
│                    @RefreshScope 工作原理                         │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  1. 标记 @RefreshScope 的 Bean 被放入一个特殊的 Scope 缓存中       │
│                                                                  │
│  2. Nacos 检测到配置变更                                         │
│       │                                                          │
│       ▼                                                          │
│  3. 发布 EnvironmentChangeEvent                                  │
│       │                                                          │
│       ▼                                                          │
│  4. RefreshScope.refreshAll() 被调用                             │
│       │                                                          │
│       ▼                                                          │
│  5. 清空 @RefreshScope Bean 的缓存（不销毁 Bean 实例本身）        │
│       │                                                          │
│       ▼                                                          │
│  6. 下次访问该 Bean 时，Spring 重新创建实例                       │
│       │                                                          │
│       ▼                                                          │
│  7. 新实例读取 Environment 中的最新配置值                         │
│                                                                  │
│  ⚠️ 注意：                                                       │
│  - 已经注入到其他 Bean 中的旧实例引用不会自动更新                  │
│  - 需要通过代理（proxyBeanMethods）或每次从容器获取来确保拿到新值  │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
```

**代码示例（如果项目需要热刷新某个配置）**：

```java
// 假设需要让 Feign 超时时间支持热刷新
@RefreshScope                              // ← 加上这个注解
@ConfigurationProperties(prefix = "spring.cloud.openfeign.client.config.default")
@Component
public class FeignTimeoutConfig {
    private int connectTimeout;
    private int readTimeout;
    // getter/setter...
}
```

---

#### 4.4.6 完整热刷新事件链路

结合本项目代码，一条配置变更的完整事件链路：

```
Nacos 控制台修改 common-config.yml → 发布
        │
        ▼
Nacos Server 通知订阅了该 dataId 的所有客户端
        │
        ▼
各微服务的 Nacos Config Client 收到通知（长轮询返回）
        │
        ▼
NacosPropertySourceLocator 拉取最新配置内容
        │
        ▼
对比 MD5，确认内容确实变更
        │
        ▼
更新 Spring Environment 中的 PropertySource
  （此时通过 environment.getProperty("xxx") 已能拿到新值）
        │
        ▼
发布 EnvironmentChangeEvent（包含变更的 key 集合）
        │
        ├──▶ NacosConfigLogger.onEnvironmentChange()
        │      └── 打印日志：变更了哪些 key，新值是什么
        │
        ├──▶ RefreshScope.refreshAll()
        │      └── 销毁所有 @RefreshScope Bean 缓存
        │           （本项目无 @RefreshScope Bean，此步骤空跑）
        │
        └──▶ Spring Cloud LoadBalancer 等框架内置监听器
               └── 各自处理配置变更
```

---

#### 4.4.7 本项目的热刷新现状总结

| 维度 | 状态 | 说明 |
|------|------|------|
| 全局开关 | ✅ 已开启 | 所有服务 `refresh-enabled: true` |
| 共享配置刷新 | ✅ 已开启 | `common-config.yml` 和 `datasource-config.yml` 均设 `refresh: true` |
| @RefreshScope 使用 | ❌ 无 | 项目当前没有任何 Bean 同时使用 `@ConfigurationProperties` + `@RefreshScope` |
| Environment 变更监听 | ✅ 有 | `NacosConfigLogger` 监听 `EnvironmentChangeEvent` |
| 实际生效的热刷新 | ⚠️ 极少 | 仅 Feign 超时、Sentinel 规则能实时生效；Gateway 路由需调 Actuator 端点 |
| 不刷新项（框架限制） | ❌ | JWT、数据源、Redis、MyBatis-Plus、Zipkin、Admin Client、DashScope 均"仅启动时加载" |
| Nacos 定义但代码未消费 | 🔴 6 个键 | `app.business.*`、`app.auth.*`、`gateway.dynamic.*`、`spring.cache.redis.*` 定义了但被硬编码覆盖或未读取 |

---

## 五、Nacos 配置导入流程

### 5.1 导入工具

```
nacos-import-dev.bat  ──调用──>  nacos-import.ps1
                                       │
                         ┌─────────────┼─────────────┐
                         │                           │
                    ① 登录获取 Token          ② 批量导入配置
                   POST /nacos/v1/auth/login    POST /nacos/v1/cs/configs
                   用户名: nacos                 9 个配置文件
                   密码: nacos                   namespace: dev
```

### 5.2 导入的 9 个配置文件

| 文件名 | 类型 | 作用 |
|--------|------|------|
| `common-config.yml` | 共享 | JWT、Feign、Sentinel、Redis、业务开关 |
| `datasource-config.yml` | 共享 | MySQL 数据源、Zipkin、Admin Client |
| `spring-cloud-framework-auth.yml` | 专属 | 登录失败限制 |
| `spring-cloud-framework-gateway.yml` | 专属 | 路由规则、白名单 |
| `spring-cloud-framework-monitor.yml` | 专属 | Admin Server 监控策略 |
| `spring-cloud-framework-service-user.yml` | 专属 | 用户服务数据源 |
| `spring-cloud-framework-service-goods.yml` | 专属 | 商品服务数据源 |
| `spring-cloud-framework-service-order.yml` | 专属 | 订单服务数据源 |
| `spring-cloud-framework-service-ai.yml` | 专属 | AI 服务数据源 + DashScope |

---

## 六、Docker 部署配置

```yaml
nacos:
  image: nacos/nacos-server:v2.3.2
  container_name: nacos
  ports:
    - "8848:8848"    # HTTP 控制台
    - "9848:9848"    # gRPC Client（服务间通信）
    - "9849:9849"    # gRPC Server（Raft 集群通信）
  environment:
    MODE: standalone
    NACOS_AUTH_ENABLE: "true"                  # 开启鉴权
    NACOS_AUTH_IDENTITY_KEY: serverIdentity    # 身份认证 Key
    NACOS_AUTH_IDENTITY_VALUE: security        # 身份认证 Value
    NACOS_AUTH_TOKEN: ...                      # JWT 签名密钥（Base64）
```

### gRPC 端口说明

| 端口 | 协议 | 用途 |
|------|------|------|
| 8848 | HTTP | 控制台 + Open API |
| 9848 | gRPC | 客户端服务发现请求 |
| 9849 | gRPC | 集群间 Raft 协议通信 |

> **规则**：gRPC 端口 = 主端口 + 1000 / + 1001

---

## 七、Nacos 配置变更检测与验证（实用指南）

本节汇总项目中通过 `NacosConfigLogger` 实现的配置变更检测机制，以及日常开发中的验证方法。

### 7.1 检测机制总览

| 检测点 | 触发时机 | 日志内容 | 作用 |
|--------|---------|---------|------|
| 启动快照 | `ApplicationReadyEvent` 应用就绪 | 所有非内部 key 及值 | 确认启动时拉取的配置是否正确 |
| 变更检测 | `EnvironmentChangeEvent` 配置变更 | 本次变更的 key 及新值 | 确认哪些配置被刷新、新值是什么 |

### 7.2 验证流程

在 Nacos 控制台修改配置后的标准验证步骤：

```
步骤 1：登录 Nacos 控制台（http://localhost:8848/nacos）
    │
    ▼
步骤 2：进入「配置管理 → 配置列表」，选择 dev 命名空间
    │
    ▼
步骤 3：找到目标配置文件（如 common-config.yml），点击「编辑」
    │
    ▼
步骤 4：修改配置项的值，点击「发布」
    │
    ▼
步骤 5：查看各微服务日志，确认出现以下日志（约 1-3 秒延迟）：
    ╔══════════════════════════════════════════════════════════════════════╗
    ║  Nacos 配置变更检测到，以下 key 已更新：
    ╠══════════════════════════════════════════════════════════════════════╣
    ║  app.business.xxx                       = new_value
    ╚══════════════════════════════════════════════════════════════════════╝
    │
    ▼
步骤 6：确认变更：
    - 日志中出现了修改的 key → 配置已生效
    - 日志中未出现 → 检查是否修改了正确的 dataId/命名空间
```

### 7.3 哪些服务会收到变更通知

取决于配置文件的引用关系：

| 修改的文件 | 会收到变更通知的服务 |
|-----------|-------------------|
| `common-config.yml` | **所有 7 个服务**（gateway、auth、monitor、user、goods、order、ai） |
| `datasource-config.yml` | **4 个服务**（user、goods、order、ai） |
| `spring-cloud-framework-service-user.yml` | 仅 **user 服务** |
| 其他服务专属配置 | 仅对应服务 |

> 因此修改 `common-config.yml` 时，需关注 **7 个服务的日志**都出现了变更日志，确保全部生效。

### 7.4 排查配置变更未生效

| 现象 | 可能原因 | 排查方法 |
|------|---------|---------|
| 日志未出现变更框线 | 修改的不是该服务引用的 dataId | 检查 bootstrap.yml 的 shared-configs 列表 |
| 日志未出现变更框线 | 命名空间不匹配 | 确认修改的命名空间与 `NACOS_NAMESPACE` 一致 |
| 日志未出现变更框线 | `refresh-enabled: false` | 检查 bootstrap.yml 配置 |
| 日志出现了变更，但业务未生效 | 该配置项属于"不热刷新"的配置 | 参考 4.4.4 节，JWT/数据源等需重启 |
| 日志出现了变更，但业务未生效 | Bean 未标注 `@RefreshScope` | 需加注解或重启服务 |

### 7.5 日志过滤技巧

`NacosConfigLogger` 自动过滤了 80+ 种 Spring 内部属性前缀，日志中只显示业务相关配置。如果在日志中查找变更记录，搜索关键词：

- `Nacos 配置变更检测到` — 快速定位所有变更事件
- `应用启动完成` — 查看启动时的配置快照

---

## 八、关键注意事项

1. **命名空间隔离**：所有配置都在 `dev` 命名空间下，生产环境需切换为 `prod`
2. **鉴权保护**：Nacos 已开启鉴权，需使用 `nacos/nacos` 登录控制台
3. **热刷新范围**：
   - `refresh-enabled: true` 只是开启能力，实际是否热刷新取决于代码如何读取配置
   - **唯一能实时生效的**：Feign 超时（`common-config.yml`）、Sentinel 规则（`common-config.yml`）
   - **需要调 Actuator 端点生效的**：Gateway 路由（`POST /actuator/gateway/refresh`）
   - **必须重启的**：JWT 密钥、MySQL 数据源、Redis 连接、MyBatis-Plus、Zipkin、Admin Client、DashScope
   - **修改无效的**：`app.business.*`、`app.auth.*`、`gateway.dynamic.*`、`spring.cache.redis.*`（Nacos 定义了但代码未消费或被硬编码覆盖）
   - 整个项目没有任何类使用 `@RefreshScope`，这是热刷新受限的根本原因
4. **共享配置**：`common-config.yml` 和 `datasource-config.yml` 被多个服务引用，修改时需评估影响范围
5. **配置重复**：`common-config.yml` 和 `datasource-config.yml` **都定义了 `spring.data.redis.*`**，实际生效值取决于 bootstrap.yml 中的加载顺序
6. **启动顺序**：Nacos 必须最先启动，否则其他服务无法注册和拉取配置
7. **配置变更验证**：修改 Nacos 配置后，观察日志中 `NacosConfigLogger` 的输出（搜索 `Nacos 配置变更检测到`），确认各服务已感知变更。但注意：**日志出现变更不代表业务已生效**，还需对照 4.4.4 节的对照表确认该配置项是否真正支持热刷新
