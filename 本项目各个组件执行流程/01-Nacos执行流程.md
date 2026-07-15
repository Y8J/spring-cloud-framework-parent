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
    ① 服务注册            ② 配置拉取              ③ 配置热刷新
          │                      │                      │
  ┌───────┴───────┐    ┌────────┴────────┐    ┌────────┴────────┐
  │ 7 个微服务    │    │ 9 个配置文件    │    │ NacosConfig-    │
  │ 启动时注册    │    │ (config/nacos/) │    │ Logger 监听变更  │
  └───────────────┘    └─────────────────┘    └─────────────────┘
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

#### 4.4.3 项目中的代码实现：`NacosConfigLogger`

**文件**：`spring-cloud-framework-common/common-core/src/main/java/com/framework/common/core/config/NacosConfigLogger.java`

这是本项目唯一与 Nacos 配置刷新直接交互的自定义组件，承担**可观测性**职责。

**实现两个接口**：

```java
@Component
public class NacosConfigLogger implements ApplicationListener<ApplicationReadyEvent> {

    // ① 启动完成后打印全部配置
    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        printConfigSnapshot("应用启动完成，Nacos 配置加载情况");
    }

    // ② 配置变更时打印变更项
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
| `EnvironmentChangeEvent` | Nacos 客户端检测到配置变更并更新 Environment 后 | 实时看到哪些 key 被刷新了，新值是什么 |

**`printConfigSnapshot` 的过滤逻辑**（`isInternalKey` 方法）：

```
打印的 key：业务配置、自定义配置（如 app.business.*、security.jwt.*）
过滤的 key：java.*、spring.*、server.*、management.*、logging.*、mybatis-plus.*、feign.*、ribbon.*...
```

过滤 80+ 种内部属性前缀，确保日志只输出业务相关的配置项，避免日志爆炸。

---

#### 4.4.4 哪些配置会热刷新，哪些不会

这是本项目的**关键设计决策**，通过 `@RefreshScope` 的使用（或不使用）来体现：

**会热刷新的配置**（通过 `Environment` 自动生效）：

| 配置项 | 来源文件 | 使用方式 | 刷新行为 |
|--------|---------|---------|---------|
| Feign 超时 | `common-config.yml` | Spring 框架内置读取 | 下次调用生效 |
| Sentinel 规则 | `common-config.yml` | Sentinel 框架内置读取 | Sentinel 自动感知 |
| Redis 连接池 | `common-config.yml` | Spring Data Redis 内置 | 需 `@RefreshScope` 配合 |
| 业务开关 `app.business.*` | `common-config.yml` | 直接通过 `Environment` 读取 | 实时生效 |

**不会热刷新的配置**（仅启动时加载一次）：

| 配置项 | 来源文件 | 原因 | 代码证据 |
|--------|---------|------|---------|
| **JWT 密钥 `security.jwt.secret`** | `common-config.yml` | 密钥变更会导致所有已签发 Token 失效 | `JwtUtil` 类注释明确写"不加 @RefreshScope" |
| JWT 过期时间 | `common-config.yml` | 同上，与密钥绑定 | `JwtUtil` 使用 `@ConfigurationProperties` 但**不加 @RefreshScope** |
| MySQL 数据源 | `datasource-config.yml` | 数据库连接池重建风险极高 | DruidDataSource 不支持热切换 |
| MyBatis-Plus 配置 | 各服务专属配置 | 配置在启动时一次性绑定 | 无 @RefreshScope 声明 |

**`JwtUtil` 不加热刷新的代码证据**：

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
// 注意：此处没有 @RefreshScope！                          ← 没有热刷新
public class JwtUtil {

    /** JWT 密钥（仅启动时加载，不加 @RefreshScope） */
    private String secret;              // ← 从 security.jwt.secret 绑定，启动后不再变化

    private long accessTokenExpire = 7200;      // ← 从 security.jwt.access-token-expire 绑定
    private long refreshTokenExpire = 604800;   // ← 从 security.jwt.refresh-token-expire 绑定
}
```

**Nacos 配置文件中的注释也印证了设计意图**：

```yaml
# config/nacos/common-config.yml
# JWT 配置（不加 @RefreshScope，仅启动时加载）
security:
  jwt:
    secret: ${JWT_SECRET:framework-jwt-secret-key-2024-please-change-in-production}
    access-token-expire: 7200
    refresh-token-expire: 604800

# Feign 超时配置（可加 @RefreshScope 动态调整）
spring:
  cloud:
    openfeign:
      client:
        config:
          default:
            connect-timeout: 5000
            read-timeout: 10000
```

```yaml
# config/nacos/datasource-config.yml
# MySQL 数据源（不加 @RefreshScope，仅启动时加载）
spring:
  datasource:
    url: ...
    username: ...
    password: ...

# Redis 配置（不加 @RefreshScope）
  data:
    redis:
      host: ...
      port: ...
```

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
| @RefreshScope 使用 | ❌ 无 | 项目当前没有任何 Bean 使用 @RefreshScope |
| Environment 变更监听 | ✅ 有 | `NacosConfigLogger` 监听 `EnvironmentChangeEvent` |
| 实际生效的热刷新 | ⚠️ 有限 | 仅 `app.business.*` 等通过 `Environment.getProperty()` 直接读取的配置能实时感知 |
| 不刷新项 | 设计如此 | JWT 密钥、数据源、MyBatis-Plus 配置均"仅启动时加载" |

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

## 七、关键注意事项

1. **命名空间隔离**：所有配置都在 `dev` 命名空间下，生产环境需切换为 `prod`
2. **鉴权保护**：Nacos 已开启鉴权，需使用 `nacos/nacos` 登录控制台
3. **热刷新范围**：
   - `refresh-enabled: true` 只是开启能力，实际是否热刷新取决于 Bean 是否标注 `@RefreshScope`
   - JWT 密钥（`security.jwt.secret`）明确**不加热刷新**，变更需重启服务
   - 数据源、MyBatis-Plus 等基础设施配置同样**不加热刷新**
   - 只有 `app.business.*` 等业务开关类配置通过 `Environment.getProperty()` 读取时可实时感知
4. **共享配置**：`common-config.yml` 和 `datasource-config.yml` 被多个服务引用，修改时需评估影响范围
5. **启动顺序**：Nacos 必须最先启动，否则其他服务无法注册和拉取配置
6. **配置变更验证**：修改 Nacos 配置后，观察日志中 `NacosConfigLogger` 的输出，确认各服务已感知变更
