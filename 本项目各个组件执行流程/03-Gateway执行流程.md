# Gateway 执行流程详解

> Spring Cloud Gateway | 端口：8080 | 响应式（WebFlux）

---

## 一、角色定位

Gateway 是系统的**唯一入口**，承担以下职责：

| 职责 | 说明 |
|------|------|
| **统一鉴权** | 所有请求到达后先经过 `AuthGlobalFilter` 校验 JWT |
| **路由转发** | 根据路径前缀将请求转发到对应的微服务 |
| **跨域处理** | `CorsConfig` 统一处理 CORS 预检请求 |
| **负载均衡** | 集成 Spring Cloud LoadBalancer，自动选择服务实例 |
| **流量控制** | 集成 Sentinel Gateway 适配器（待启用） |

---

## 二、请求处理全流程

### 2.1 时序图

```mermaid
sequenceDiagram
    participant Client as 客户端
    participant GW as Gateway (8080)
    participant CORS as CorsConfig
    participant Auth as AuthGlobalFilter
    participant Redis as Redis
    participant Nacos as Nacos
    participant Service as 后端微服务

    Client->>GW: HTTP 请求
    GW->>CORS: 处理 CORS 预检（OPTIONS）
    CORS-->>GW: 添加跨域响应头
    
    GW->>Auth: 进入全局过滤器
    Auth->>Auth: 获取请求路径
    Auth->>Auth: 匹配白名单
    alt 白名单路径
        Auth->>Service: 直接放行
    else 非白名单
        Auth->>Auth: 提取 Authorization Header
        alt 无 Token
            Auth-->>Client: 401 未提供认证令牌
        else 有 Token
            Auth->>Redis: 检查 Token 是否在黑名单
            alt Token 在黑名单
                Auth-->>Client: 401 令牌已失效
            else Token 不在黑名单
                Auth->>Auth: JwtUtil.validateToken()
                alt Token 无效
                    Auth-->>Client: 401 令牌无效
                else Token 有效
                    Auth->>Auth: 提取 userId、username、perms
                    Auth->>GW: 注入 X-User-Id、X-Username、X-User-Perms
                    Auth->>Service: 放行请求
                end
            end
        end
    end
    
    GW->>Nacos: 查询服务实例列表
    Nacos-->>GW: 返回可用实例
    GW->>GW: LoadBalancer 选择实例
    GW->>Service: 转发请求（含透传 Header）
    Service-->>GW: 响应
    GW-->>Client: 返回响应
```

### 2.2 白名单路径

```java
// AuthGlobalFilter.java
List<String> whitelistPaths = List.of(
    "/auth/login",          // 登录接口
    "/auth/logout",         // 退出登录
    "/auth/refresh",        // Token 刷新
    "/v3/api-docs/**",      // API 文档
    "/doc.html",            // Knife4j 文档页
    "/webjars/**",          // 静态资源
    "/favicon.ico",         // 网站图标
    "/actuator/**"          // 监控端点
);
```

---

## 三、路由转发机制

### 3.1 路由规则（Nacos gateway 配置）

```yaml
# spring-cloud-framework-gateway.yml
spring:
  cloud:
    gateway:
      routes:
        # 认证服务路由
        - id: auth-route
          uri: lb://spring-cloud-framework-auth
          predicates:
            - Path=/auth/**
          filters:
            - StripPrefix=0

        # 用户服务路由
        - id: user-route
          uri: lb://spring-cloud-framework-service-user
          predicates:
            - Path=/user/**
          filters:
            - StripPrefix=0

        # 商品服务路由
        - id: goods-route
          uri: lb://spring-cloud-framework-service-goods
          predicates:
            - Path=/goods/**
          filters:
            - StripPrefix=0

        # 订单服务路由
        - id: order-route
          uri: lb://spring-cloud-framework-service-order
          predicates:
            - Path=/order/**
          filters:
            - StripPrefix=0

        # AI 服务路由
        - id: ai-route
          uri: lb://spring-cloud-framework-service-ai
          predicates:
            - Path=/ai/**
          filters:
            - StripPrefix=0
```

### 3.2 路由匹配流程

```mermaid
flowchart LR
    A[请求 /user/info] --> B{Predicate 匹配}
    B -->|Path=/auth/**| C[auth-route ❌]
    B -->|Path=/user/**| D[user-route ✅]
    B -->|Path=/goods/**| E[goods-route ❌]
    B -->|Path=/order/**| F[order-route ❌]
    B -->|Path=/ai/**| G[ai-route ❌]
    D --> H[lb://spring-cloud-framework-service-user]
    H --> I[Nacos 获取实例列表]
    I --> J[LoadBalancer 选择实例]
    J --> K[转发请求到 user-service]
```

---

## 四、JWT 鉴权详细流程

### 4.1 Token 校验步骤

```mermaid
flowchart TD
    A[请求到达 AuthGlobalFilter] --> B{路径在白名单?}
    B -->|是| Z[直接放行]
    B -->|否| C[提取 Authorization Header]
    C --> D{Header 存在且以 Bearer 开头?}
    D -->|否| E[返回 401：未提供认证令牌]
    D -->|是| F[提取 Token 字符串]
    F --> G[构造 Redis Key: token:blacklist:xxx]
    G --> H{Redis 中存在该 Key?}
    H -->|是| I[返回 401：令牌已失效]
    H -->|否| J[JwtUtil.validateToken]
    J --> K{Token 签名有效? 未过期?}
    K -->|否| L[返回 401：令牌无效]
    K -->|是| M[解析 Token Payload]
    M --> N[注入 Header: X-User-Id]
    M --> O[注入 Header: X-Username]
    M --> P[注入 Header: X-User-Perms]
    N & O & P --> Q[chain.filter → 转发到下游服务]
```

### 4.2 Token 透传

Gateway 验证通过后，将用户信息注入请求头，下游服务通过以下方式获取：

```java
// 方式一：直接读取 Header
String userId = request.getHeader("X-User-Id");

// 方式二：SecurityUtil 工具类（推荐）
Long userId = SecurityUtil.getCurrentUserId();
String username = SecurityUtil.getCurrentUsername();
```

### 4.3 Feign 调用透传

服务间通过 Feign 调用时，`FeignAuthRequestInterceptor` 自动透传用户信息：

```java
// FeignAuthRequestInterceptor.java
public class FeignAuthRequestInterceptor implements RequestInterceptor {
    @Override
    public void apply(RequestTemplate template) {
        // 从当前请求上下文获取 Header，自动添加到 Feign 请求
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes) {
            HttpServletRequest request = ((ServletRequestAttributes) attributes).getRequest();
            String userId = request.getHeader("X-User-Id");
            if (userId != null) {
                template.header("X-User-Id", userId);
                template.header("X-Username", request.getHeader("X-Username"));
            }
        }
    }
}
```

---

## 五、CORS 跨域配置

```java
// CorsConfig.java
@Configuration
public class CorsConfig {
    @Bean
    public CorsWebFilter corsWebFilter() {
        CorsConfiguration config = new CorsConfiguration();
        config.addAllowedOriginPattern("*");     // 允许所有来源
        config.addAllowedMethod("*");             // 允许所有 HTTP 方法
        config.addAllowedHeader("*");             // 允许所有请求头
        config.setAllowCredentials(true);         // 允许携带 Cookie
        config.setMaxAge(3600L);                  // 预检缓存 1 小时

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return new CorsWebFilter(source);
    }
}
```

---

## 六、过滤器执行顺序

| 顺序 | 过滤器 | 类型 | 说明 |
|------|--------|------|------|
| 1 | `NettyRoutingFilter` | 系统内置 | Netty 路由 |
| 2 | `CorsWebFilter` | 自定义 | CORS 跨域处理 |
| 3 | `AuthGlobalFilter` | 自定义 | JWT 鉴权（Ordered.HIGHEST_PRECEDENCE） |
| 4 | `LoadBalancerClientFilter` | 系统内置 | 负载均衡 |
| 5 | `NettyWriteResponseFilter` | 系统内置 | 响应写入 |

---

## 七、关键注意事项

1. **响应式编程**：Gateway 基于 WebFlux，不能使用阻塞 API（如 `Thread.sleep`、JDBC 等）
2. **数据库排除**：Gateway 启动类排除了 `DataSourceAutoConfiguration`，不直连数据库
3. **Token 黑名单**：退出登录时 Access Token 加入 Redis 黑名单，TTL 与 Token 剩余有效期一致
4. **白名单安全**：生产环境需严格控制白名单，避免敏感接口被绕过鉴权
5. **负载均衡**：使用 Spring Cloud LoadBalancer（非 Ribbon），基于 Nacos 服务发现
