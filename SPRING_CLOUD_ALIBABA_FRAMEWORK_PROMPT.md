# Spring Cloud Alibaba 通用框架项目提示词

## 项目概述

基于 **Spring Cloud Alibaba** 构建的企业级微服务通用框架，采用前后端分离架构，集成服务注册发现、API 网关、认证鉴权、链路追踪、服务监控、AI 智能对话等能力，可作为新项目的快速启动脚手架。

## 技术栈

### 后端核心技术

| 类别 | 技术 | 版本要求 |
|------|------|----------|
| 基础框架 | Spring Boot | 3.x |
| 微服务治理 | Spring Cloud Alibaba | 2023.x |
| 注册中心/配置中心 | Nacos | 2.x Client |
| API 网关 | Spring Cloud Gateway | — |
| 远程调用 | OpenFeign + Spring Cloud LoadBalancer | — |
| 服务监控 | Spring Boot Admin | — |
| 链路追踪 | Micrometer Tracing (Sleuth 替代) + Zipkin | — |
| 认证鉴权 | JWT + Redis Token 黑名单 | — |
| 数据库 | MySQL 8.0 + MyBatis-Plus | 3.5+ |
| 缓存 | Redis（缓存、分布式令牌、限流） | 7.x |
| 向量数据库 | Qdrant（AI 模块 RAG 知识库） | — |
| AI 能力 | Spring AI Alibaba | 仅在 ai 模块引入 |

> **注意**：Spring Cloud 2022.x 起已移除 Sleuth，改用 Micrometer Tracing。若你坚持使用 Sleuth，需自行管理版本兼容性。

### 前端技术

| 类别 | 技术 |
|------|------|
| 框架 | Vue 3 + Vite |
| UI 组件库 | Element Plus |
| 状态管理 | Pinia |
| HTTP 客户端 | Axios |
| 路由 | Vue Router |

## 模块划分

```
spring-cloud-framework-parent/              # 父 POM，统一依赖管理
├── spring-cloud-framework-common/          # 公共模块（聚合模块）
│   ├── common-core/                        # 核心工具：统一响应、异常处理、分页
│   ├── common-security/                    # 安全组件：JWT 工具、权限注解
│   ├── common-feign/                       # Feign 组件：拦截器、错误解码器
│   ├── common-swagger/                     # 接口文档：Knife4j/SpringDoc
│   └── common-ai-starter/                  # AI 基础自动配置（仅极简配置）
├── spring-cloud-framework-gateway/         # 网关服务（端口 8080）
├── spring-cloud-framework-auth/            # 认证服务（端口 8081）
├── spring-cloud-framework-service-user/    # 用户服务（端口 8082）
├── spring-cloud-framework-service-goods/   # 商品服务（端口 8084）
├── spring-cloud-framework-service-order/   # 订单服务（端口 8085）
├── spring-cloud-framework-service-ai/      # AI 智能服务（端口 8086）
├── spring-cloud-framework-monitor/         # Spring Boot Admin 监控服务（端口 9090）
├── spring-cloud-framework-generator/       # 代码生成器
├── spring-cloud-framework-admin-vue/       # 前端管理界面（端口 3000）
├── sql/                                    # 数据库初始化脚本
├── config/nacos/                           # Nacos 配置导出文件
└── docs/                                   # 业务设计文档
```

## 依赖隔离约束

### AI 依赖严格隔离

- **`spring-cloud-framework-service-ai`** 是唯一允许引入 `spring-ai-alibaba-starter` 的模块
- **其他所有服务模块**（gateway、auth、user、goods、order）禁止引入任何 AI 相关依赖（包括 `spring-ai-*`、向量数据库 SDK、RAG 相关库）
- `common-ai-starter` 仅提供极简的自动配置骨架（如 `AiAutoConfiguration` 空壳类、`@EnableAi` 注解等），**不传递任何 AI 相关依赖**。它的作用是：当 ai 模块存在时，提供统一的自动配置入口；当 ai 模块不存在时，不引入任何多余依赖
- `common-ai-starter` 的自动配置通过 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 文件声明（Spring Boot 3.x 方式，不再使用 `spring.factories`）
- 父 POM 的 `<dependencyManagement>` 中 AI 依赖必须标记 `scope=import` 且不在公共模块中声明

### 数据库隔离

- 每个业务服务使用独立数据库：`framework_user`、`framework_goods`、`framework_order`、`framework_ai`
- 服务间不允许直接访问对方数据库，必须通过 Feign 接口调用

## 各模块职责

### 1. spring-cloud-framework-gateway（网关）

- 统一入口，路由转发到下游服务
- 全局 JWT 认证过滤器：校验 Token 有效性、检查 Redis 黑名单
- 解析 Token 后将用户信息注入请求头（`X-User-Id`、`X-Username`）传递给下游
- CORS 跨域配置
- 白名单路径放行（登录、注册等公开接口）
- 集成 Zipkin 链路追踪、Spring Boot Admin 监控端点

### 2. spring-cloud-framework-auth（认证服务）

- 用户登录：BCrypt 密码校验，签发 Access Token + Refresh Token
- Token 刷新：校验 Refresh Token 后签发新 Token 对
- 退出登录：将 Access Token 加入 Redis 黑名单，设置过期时间
- 通过 Feign 调用 user-service 获取用户详细信息
- 登录失败次数限制（Redis 计数器）：同一账号连续失败 5 次后锁定 30 分钟，期间即使密码正确也拒绝登录；登录成功后重置计数器

### 3. spring-cloud-framework-service-user（用户服务）

- RBAC 权限模型：用户 → 角色 → 菜单/权限
- 核心表：`sys_user`、`sys_role`、`sys_menu`、`sys_user_role`、`sys_role_menu`
- 提供 Feign 内部接口供其他服务获取用户信息、校验权限
- 对外 REST API：用户 CRUD、角色管理、菜单树管理、权限分配
- 密码使用 BCrypt 加密存储

### 4. spring-cloud-framework-service-goods（商品服务）

- 商品管理：CRUD、上架/下架、库存管理
- 商品基础信息缓存（Redis）：查询时先查缓存，缓存未命中则查数据库并回写缓存；商品更新/下架时主动删除缓存（Cache Aside 模式）
- 提供 Feign 接口供 order-service 校验商品是否存在、库存是否充足
- 支持分页查询、条件筛选

### 5. spring-cloud-framework-service-order（订单服务）

- 订单创建：调用 goods-service Feign 接口校验商品和库存
- 订单状态流转：待支付 → 已支付 → 已发货 → 已完成 → 已取消
- 订单列表查询（分页、条件筛选）
- 通过 Feign 获取当前登录用户信息

### 6. spring-cloud-framework-service-ai（AI 智能服务）

- 集成 Spring AI Alibaba（DashScope/通义千问）
- 同步对话 + SSE 流式对话
- 提示词模板管理（支持 `{variable}` 占位符变量替换）
- 对话历史记录存储与查询
- Qdrant 向量数据库集成：知识库文档向量化存储、RAG 检索增强生成
- 独立数据库 `framework_ai`，不与其他业务库耦合

### 7. spring-cloud-framework-monitor（监控服务 — Spring Boot Admin Server）

- 基于 Spring Boot Admin Server 的独立监控服务（端口 9090）
- 通过 Nacos 服务发现自动发现所有注册的微服务
- Web 监控看板：查看各服务的健康状态、内存使用、线程信息、GC 情况
- 日志级别在线调整（无需重启目标服务）
- 支持查看各服务的环境变量、配置信息
- 支持邮件/钉钉/企业微信等告警通知
- 依赖：`spring-boot-admin-starter-server`（不需要引入业务相关的公共模块）

### 8. spring-cloud-framework-admin-vue（前端）

- 登录/退出、Token 自动刷新
- 仪表盘首页
- 用户管理、角色管理、菜单管理（树形展示）
- 商品列表、订单列表
- AI 提示词模板管理、AI 对话日志查看
- Axios 拦截器：自动携带 Token、401 自动跳转登录

## 服务间调用关系

```mermaid
graph TD
    Client[前端 / 外部客户端] --> Gateway[Gateway :8080]
    
    Gateway --> Auth[Auth Service :8081]
    Gateway --> User[User Service :8082]
    Gateway --> Goods[Goods Service :8084]
    Gateway --> Order[Order Service :8085]
    Gateway --> AI[AI Service :8086]
    
    Auth -- Feign --> User
    Order -- Feign --> Goods
    Order -- Feign --> User
    AI -- Feign --> User
    
    Gateway -- Token校验 --> Redis[(Redis)]
    Auth -- Token黑名单 --> Redis
    
    User --> MySQL_User[(MySQL framework_user)]
    Goods --> MySQL_Goods[(MySQL framework_goods)]
    Order --> MySQL_Order[(MySQL framework_order)]
    AI --> MySQL_AI[(MySQL framework_ai)]
    AI --> Qdrant[(Qdrant 向量库)]
    
    subgraph 注册中心 & 配置中心
        Nacos
    end
    
    Gateway -.-> Nacos
    Auth -.-> Nacos
    User -.-> Nacos
    Goods -.-> Nacos
    Order -.-> Nacos
    AI -.-> Nacos
    
    subgraph 监控
        Monitor[Spring Boot Admin :9090]
        Zipkin
    end
    
    Gateway -.-> Monitor
    Auth -.-> Monitor
    User -.-> Monitor
    Goods -.-> Monitor
    Order -.-> Monitor
    AI -.-> Monitor
    Monitor -.-> Nacos
    
    Gateway -- 链路追踪上报 --> Zipkin
    Auth -- 链路追踪上报 --> Zipkin
    User -- 链路追踪上报 --> Zipkin
    Goods -- 链路追踪上报 --> Zipkin
    Order -- 链路追踪上报 --> Zipkin
    AI -- 链路追踪上报 --> Zipkin
```

## 认证流程

```mermaid
sequenceDiagram
    participant Client as 前端
    participant Gateway as Gateway
    participant Auth as Auth Service
    participant User as User Service
    participant Redis as Redis

    Client->>Gateway: POST /auth/login (username, password)
    Gateway->>Auth: 转发登录请求（白名单放行）
    Auth->>User: Feign 查询用户信息
    User-->>Auth: 返回用户（含加密密码）
    Auth->>Auth: BCrypt 校验密码
    Auth->>Redis: 缓存登录失败次数
    Auth->>Auth: 生成 Access Token + Refresh Token
    Auth-->>Gateway: 返回 Token 对
    Gateway-->>Client: 返回 Token 对

    Note over Client,Gateway: 后续请求携带 Access Token

    Client->>Gateway: GET /user/info (Header: Authorization)
    Gateway->>Redis: 检查 Token 是否在黑名单
    Gateway->>Gateway: JWT 解析，注入 X-User-Id/X-Username
    Gateway->>User: 转发请求（携带用户头）
    User-->>Client: 返回用户信息

    Note over Client,Auth: Token 过期 → 刷新

    Client->>Gateway: POST /auth/refresh (Refresh Token)
    Gateway->>Auth: 转发刷新请求
    Auth->>Auth: 校验 Refresh Token
    Auth-->>Client: 返回新 Token 对

    Note over Client,Auth: 退出登录

    Client->>Gateway: POST /auth/logout
    Gateway->>Auth: 转发退出请求
    Auth->>Redis: Access Token 加入黑名单（TTL = Token剩余有效期）
    Auth-->>Client: 退出成功
```

## 基础设施要求

| 组件 | 端口 | 用途 |
|------|------|------|
| Nacos | 8848 | 服务注册发现 + 配置中心 |
| MySQL | 3306 | 关系数据库（4 个库） |
| Redis | 6379 | 缓存 + Token 黑名单 + 限流 |
| Zipkin | 9411 | 链路追踪数据收集 |
| Qdrant | 6333/6334 | 向量数据库（AI 模块） |
| Spring Boot Admin | 9090 | 服务健康监控看板 |

### 版本对应关系（必须严格匹配）

| Spring Boot | Spring Cloud | Spring Cloud Alibaba | Nacos Client |
|-------------|-------------|----------------------|--------------|
| 3.2.x | 2023.0.1 | 2023.0.1.0 | 2.3.x |
| 3.3.x | 2023.0.3 | 2023.0.1.3 | 2.3.x |

> **推荐使用 Spring Boot 3.2.5 + Spring Cloud 2023.0.1 + Spring Cloud Alibaba 2023.0.1.0**，这是目前最稳定的组合。

## 关键设计要点

1. **依赖隔离**：AI 依赖严格限定在 ai 模块，父 POM 通过 `<dependencyManagement>` 管理版本但不传递
2. **数据库隔离**：每个服务独立数据库，通过 Feign 跨服务调用，禁止直连其他服务数据库
3. **安全**：JWT 密钥、数据库密码等敏感配置从 Nacos 配置中心读取，禁止硬编码
4. **网关鉴权**：所有鉴权逻辑在 Gateway 全局过滤器完成，下游服务通过请求头获取用户信息
5. **Feign 拦截器**：自动传递用户上下文（`X-User-Id`、`X-Username`）到下游服务
6. **统一响应**：所有接口使用 `Result<T>` 统一返回格式（code、message、data）
7. **全局异常处理**：`@RestControllerAdvice` 统一拦截异常，返回标准错误响应
8. **接口文档**：Knife4j/SpringDoc 自动生成，支持在线调试
9. **链路追踪**：Gateway 入口生成 TraceId，全链路透传至 Zipkin
10. **服务监控**：所有服务（含 Monitor）注册到 Spring Boot Admin，统一查看健康状态

## Nacos 配置中心与动态刷新

### 核心要求

**所有服务的业务配置必须从 Nacos 配置中心读取，且支持热部署**：在 Nacos 控制台修改配置后，服务端配置必须立即生效，**无需重启服务**。

### 依赖引入

#### 父 POM 中必须引入 `spring-cloud-starter-bootstrap`

Spring Cloud 2022.x（对应 Spring Boot 3.x）默认不再读取 `bootstrap.yml`，必须显式添加：

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-bootstrap</artifactId>
</dependency>
```

#### 各服务模块必须引入 Nacos Config Starter

```xml
<dependency>
    <groupId>com.alibaba.cloud</groupId>
    <artifactId>spring-cloud-starter-alibaba-nacos-config</artifactId>
</dependency>
```

### bootstrap.yml 配置模板

每个服务模块必须包含 `src/main/resources/bootstrap.yml`，配置如下：

```yaml
spring:
  application:
    name: ${service-name}          # 如 spring-cloud-framework-gateway
  cloud:
    nacos:
      discovery:
        server-addr: ${NACOS_ADDR:127.0.0.1:8848}
        namespace: ${NACOS_NAMESPACE:public}
        group: DEFAULT_GROUP
      config:
        server-addr: ${NACOS_ADDR:127.0.0.1:8848}
        namespace: ${NACOS_NAMESPACE:public}   # 生产环境使用独立命名空间
        group: DEFAULT_GROUP
        file-extension: yml
        refresh-enabled: true                   # 【关键】启用配置自动刷新
        shared-configs:                         # 共享配置
          - data-id: common-config.yml
            group: DEFAULT_GROUP
            refresh: true                       # 【关键】共享配置也支持刷新
        extension-configs:                      # 扩展配置（按需）
          - data-id: datasource-config.yml
            group: DEFAULT_GROUP
            refresh: true
```

### application.yml 与 bootstrap.yml 分工

| 文件 | 用途 | 内容 |
|------|------|------|
| `bootstrap.yml` | Nacos 连接配置（**最先加载**） | `spring.application.name`、`spring.cloud.nacos.discovery.*`、`spring.cloud.nacos.config.*` |
| `application.yml` | 本地默认配置（**后加载，会被 Nacos 覆盖**） | `server.port`、`spring.profiles.active`、本地开发用的兜底值 |

`application.yml` 示例：

```yaml
server:
  port: 8080
spring:
  profiles:
    active: ${SPRING_PROFILES_ACTIVE:dev}
```

> **原则**：能放 Nacos 的配置尽量放 Nacos，`application.yml` 只保留服务启动必需的最小配置（端口、profile）。Nacos 不可用时，服务应能使用 `application.yml` 中的兜底值启动。

### @RefreshScope 使用规范

#### 1. 需要动态刷新的 Bean：必须加 `@RefreshScope`

```java
@Slf4j
@Component
@RefreshScope
public class AppConfig {

    @Value("${app.switch.new-feature:false}")
    private boolean newFeatureEnabled;

    @Value("${app.limit.max-requests:100}")
    private int maxRequests;

    public boolean isNewFeatureEnabled() {
        return newFeatureEnabled;
    }

    public int getMaxRequests() {
        return maxRequests;
    }
}
```

#### 2. 推荐：使用 `@ConfigurationProperties` + `@RefreshScope`

相比 `@Value`，`@ConfigurationProperties` 支持类型安全、批量绑定、JSR-303 校验。

**方式一（推荐）：使用 `@Component` 直接注册**

```java
@Slf4j
@Getter
@Setter
@Component
@RefreshScope
@ConfigurationProperties(prefix = "app.business")
public class BusinessProperties {
    // ...
}
```

**方式二：通过 `@EnableConfigurationProperties` 注册**（在启动类或配置类上声明）

```java
@SpringBootApplication
@EnableConfigurationProperties(BusinessProperties.class)
public class ServiceApplication {
    // ...
}
```

同时需要在模块 `pom.xml` 中添加注解处理器依赖，以消除 IDE 警告：

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-configuration-processor</artifactId>
    <optional>true</optional>
</dependency>
```

```java
@Slf4j
@Getter
@Setter
@Component
@RefreshScope
@ConfigurationProperties(prefix = "app.business")
public class BusinessProperties {

    /** 功能开关 */
    private Map<String, Boolean> switches = new HashMap<>();

    /** 限流配置 */
    private RateLimitConfig rateLimit = new RateLimitConfig();

    /** 业务参数 */
    private Map<String, String> params = new HashMap<>();

    @Getter
    @Setter
    public static class RateLimitConfig {
        private int maxRequests = 100;
        private int windowSeconds = 60;
    }
}
```

> **注意**：`@RefreshScope` 会创建 CGLIB 代理对象，如果使用 `@Data`（包含 `equals/hashCode`），在代理场景下可能导致集合操作（如 `HashSet`、`HashMap`）行为异常。建议使用 `@Getter` + `@Setter` 替代 `@Data`。

对应 Nacos 中的配置：

```yaml
app:
  business:
    switches:
      enable-discount: true
      enable-new-user-gift: false
    rate-limit:
      max-requests: 200
      window-seconds: 30
    params:
      order-timeout-minutes: "30"
      max-retry-count: "3"
```

#### 3. 哪些 Bean 必须加 `@RefreshScope`

| 场景 | 是否加 @RefreshScope | 说明 |
|------|---------------------|------|
| 读取业务开关、阈值、参数 | ✅ 必须加 | 改了 Nacos 配置立即生效 |
| 读取数据库连接信息 | ❌ 不加 | 连接池不支持热切换，需重启 |
| 读取 Redis 连接信息 | ❌ 不加 | 连接池不支持热切换，需重启 |
| 读取 JWT 密钥 | ❌ 不加 | 安全敏感配置，应重启后重新加载 |
| Feign Client 超时配置 | ✅ 建议加 | 方便动态调整调用超时 |
| 限流参数 | ✅ 必须加 | 运维需要实时调整 |
| 日志级别 | ✅ 必须加 | 排查问题时临时调整 |
| 定时任务 cron | ❌ 不加 | 需配合 `@Scheduled` 动态调度方案 |

#### 4. Gateway 路由配置动态刷新

Gateway 的路由配置如需从 Nacos 读取并支持动态刷新，使用 `@ConfigurationProperties` 方式：

```java
@Getter
@Setter
@Component
@RefreshScope
@ConfigurationProperties(prefix = "gateway.dynamic")
public class GatewayDynamicProperties {

    /** 白名单路径（支持动态修改） */
    private List<String> whitelistPaths = new ArrayList<>();

    /** 限流规则 */
    private Map<String, Integer> rateLimitRules = new HashMap<>();
}
```

### 敏感配置处理

数据库密码、Redis 密码、JWT 密钥等敏感配置：

1. **不得使用 `@RefreshScope`** — 避免运行时敏感配置被意外刷新
2. **在 Nacos 中加密存储** — 建议使用 Nacos 的配置加密插件或第三方密钥管理服务
3. **仅在启动时加载一次** — 使用 `@ConfigurationProperties` 但不加 `@RefreshScope`

```java
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "security.jwt")
public class JwtProperties {
    /** JWT 密钥 — 不加 @RefreshScope，仅启动时加载 */
    private String secret;
    private long accessTokenExpire = 7200;
    private long refreshTokenExpire = 604800;
}
```

### Nacos 配置分层策略

```
Nacos 命名空间: framework-dev / framework-prod
├── common-config.yml          (共享配置，所有服务共用)
│   ├── JWT 密钥、过期时间
│   ├── Feign 超时配置
│   ├── 全局异常消息模板
│   └── 通用开关
│
├── datasource-config.yml      (数据源配置，所有服务共用)
│   ├── MySQL 连接信息
│   └── Redis 连接信息
│
├── spring-cloud-framework-gateway.yml  (网关专属配置)
│   ├── 路由规则
│   ├── CORS 配置
│   ├── 白名单路径
│   └── 限流参数
│
├── spring-cloud-framework-auth.yml     (认证服务专属)
│   ├── 登录失败限制次数
│   ├── Token 过期时间覆盖
│   └── 验证码开关
│
├── spring-cloud-framework-service-user.yml
├── spring-cloud-framework-service-goods.yml
├── spring-cloud-framework-service-order.yml
├── spring-cloud-framework-service-ai.yml
└── spring-cloud-framework-monitor.yml     (监控服务专属配置)
```

### 配置变更监听（可选增强）

如需在配置变更时执行自定义逻辑（如清空本地缓存、重新加载规则），可使用 `ApplicationListener`：

```java
@Slf4j
@Component
public class ConfigChangeListener implements ApplicationListener<RefreshScopeRefreshedEvent> {

    @Override
    public void onApplicationEvent(RefreshScopeRefreshedEvent event) {
        log.info("Nacos 配置已刷新，执行自定义刷新逻辑...");
        // 清空本地缓存
        // 重新加载业务规则
        // 通知其他组件配置已变更
    }
}
```

### 配置刷新验证

修改 Nacos 中的配置后，验证是否生效：

1. **查看日志**：`log.info("配置刷新后新值: {}", config.getXxx())` 打印新值确认
2. **调用接口**：提供一个配置查询接口，GET 请求返回当前生效的配置值
3. **Nacos 控制台**：查看服务的"监听者"列表，确认服务已订阅该配置

### 注意事项

1. **`refresh-enabled: true` 是默认值**，但必须显式声明以确保行为明确
2. **共享配置和扩展配置中的 `refresh: true` 也必须显式声明**，否则这些配置不会自动刷新
3. **`@RefreshScope` 标注的 Bean 是懒加载的**，只有首次使用时才初始化
4. **修改 Nacos 配置后**，服务端通过长轮询机制感知变更，通常在 1-3 秒内生效
5. **`@RefreshScope` 会重新创建 Bean**，确保 Bean 是无状态的，或能正确处理重新初始化

## MyBatis-Plus 配置要求

### 必备配置

每个使用数据库的服务模块（user、goods、order、ai）必须在 Nacos 专属配置中声明 MyBatis-Plus 配置：

```yaml
mybatis-plus:
  configuration:
    map-underscore-to-camel-case: true       # 驼峰映射
    log-impl: org.apache.ibatis.logging.slf4j.Slf4jImpl
  global-config:
    db-config:
      id-type: auto                          # 主键自增
      logic-delete-field: deleted            # 逻辑删除字段
      logic-delete-value: 1                  # 已删除值
      logic-not-delete-value: 0              # 未删除值
```

### 分页插件（必须）

每个服务模块必须配置 MyBatis-Plus 分页插件，否则分页查询不生效：

```java
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 分页插件
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        // 乐观锁插件（按需）
        // interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        return interceptor;
    }
}
```

### 实体类基类（推荐）

提取公共字段到基类，避免每个 Entity 重复声明。`BaseEntity` 和 `MyMetaObjectHandler` 放在 `common-core` 模块中，所有业务服务通过依赖 `common-core` 复用：

```java
@Getter
@Setter
public abstract class BaseEntity implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
```

配合 `BaseEntity` 的自动填充，需要实现 `MetaObjectHandler`：

```java
@Slf4j
@Component
public class MyMetaObjectHandler implements MetaObjectHandler {

    @Override
    public void insertFill(MetaObject metaObject) {
        this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, LocalDateTime.now());
        this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        this.strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
    }
}
```

## 启动顺序

```
1. 基础设施：Nacos → MySQL → Redis → Zipkin → Qdrant（可选）
2. Nacos 配置导入：命名空间 + 各服务配置
3. 后端服务启动顺序：
   Gateway → Auth → User → Goods → Order → AI → Monitor
4. 前端：npm install → npm run dev
```
