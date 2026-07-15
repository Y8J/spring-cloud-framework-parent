# Common 公共模块执行流程详解

> 5 个子模块：common-core / common-feign / common-security / common-ai-starter / common-swagger

---

## 一、角色定位

Common 模块是所有微服务的**公共基础组件库**，提供统一的结果封装、异常处理、安全工具、Feign 配置等。

| 子模块 | 职责 |
|--------|------|
| **common-core** | 基础类：Result、BaseEntity、异常、常量、Nacos 配置监听 |
| **common-feign** | Feign 拦截器（用户透传）、错误解码器 |
| **common-security** | JWT 工具、AOP 权限校验（@PreAuthorizePerm） |
| **common-ai-starter** | AI 自动配置（@EnableAi） |
| **common-swagger** | Knife4j 接口文档自动配置 |

---

## 二、common-core 核心组件

### 2.1 Result 统一响应

```java
@Data
public class Result<T> {
    private int code;
    private String message;
    private T data;

    public static <T> Result<T> success(T data) { ... }
    public static <T> Result<T> error(String message) { ... }
    public static <T> Result<T> error(int code, String message) { ... }
}
```

**响应格式**：
```json
{"code": 200, "message": "操作成功", "data": {...}}
{"code": 500, "message": "系统异常", "data": null}
```

### 2.2 全局异常处理

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException e) {
        return Result.error(e.getCode(), e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("系统异常", e);
        return Result.error(ErrorCode.SYSTEM_ERROR.getCode(), "系统繁忙");
    }
}
```

### 2.3 NacosConfigLogger

```java
@Component
public class NacosConfigLogger 
    implements ApplicationListener<ApplicationReadyEvent> {

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        // 启动完成后打印所有 Nacos 配置
    }

    @EventListener(EnvironmentChangeEvent.class)
    public void onEnvironmentChange(EnvironmentChangeEvent event) {
        // Nacos 配置变更时打印变更的 key
    }
}
```

### 2.4 常量定义

```java
public class Constants {
    public static final String REDIS_TOKEN_BLACKLIST_PREFIX = "token:blacklist:";
    public static final String REDIS_LOGIN_FAIL_PREFIX = "login:fail:";
    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USERNAME = "X-Username";
    public static final String HEADER_USER_PERMS = "X-User-Perms";
}
```

---

## 三、common-feign 核心组件

### 3.1 请求拦截器

```java
public class FeignAuthRequestInterceptor implements RequestInterceptor {
    @Override
    public void apply(RequestTemplate template) {
        // 从 RequestContext 获取当前用户信息
        // 自动添加到 Feign 请求 Header
        // 实现服务间用户上下文透传
    }
}
```

### 3.2 错误解码器

```java
public class FeignErrorDecoder implements ErrorDecoder {
    @Override
    public Exception decode(String methodKey, Response response) {
        // 解析远端服务返回的异常
        // 转换为本地 BusinessException
    }
}
```

### 3.3 自动配置

```java
@Configuration
public class FeignAutoConfiguration {
    @Bean
    public FeignAuthRequestInterceptor feignAuthRequestInterceptor() { ... }
    
    @Bean
    public FeignErrorDecoder feignErrorDecoder() { ... }
}
```

通过 `spring.factories` 自动装配：
```
org.springframework.boot.autoconfigure.EnableAutoConfiguration=\
com.framework.common.feign.config.FeignAutoConfiguration
```

---

## 四、common-security 核心组件

### 4.1 JWT 工具

```java
@Component
@ConfigurationProperties(prefix = "security.jwt")
public class JwtUtil {
    private String secret;
    private long accessTokenExpire;    // 7200 秒
    private long refreshTokenExpire;   // 604800 秒

    public String generateAccessToken(Long userId, String username) { ... }
    public String generateRefreshToken(Long userId, String username) { ... }
    public boolean validateToken(String token) { ... }
    public Long getUserIdFromToken(String token) { ... }
    public String getUsernameFromToken(String token) { ... }
}
```

**配置来源**（Nacos common-config.yml）：
```yaml
security:
  jwt:
    secret: framework-jwt-secret-key-2024-please-change-in-production
    access-token-expire: 7200
    refresh-token-expire: 604800
```

### 4.2 @PreAuthorizePerm 权限注解

```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface PreAuthorizePerm {
    String[] value() default {};  // 权限标识数组，空则仅需登录
}
```

### 4.3 AOP 切面

```java
@Aspect
@Component
public class PreAuthorizePermAspect {

    @Around("@annotation(preAuthorizePerm)")
    public Object checkPerm(ProceedingJoinPoint joinPoint, 
                            PreAuthorizePerm preAuthorizePerm) {
        // 1. 获取请求头中的 X-User-Id
        // 2. 如果为空 → 抛出 401
        // 3. 获取注解中的权限标识
        // 4. 如果为空（仅需登录）→ 放行
        // 5. 获取 X-User-Perms 与所需权限比对
        // 6. 不匹配 → 抛出 403
        // 7. 匹配 → 放行
    }
}
```

### 4.4 SecurityUtil 工具类

```java
public class SecurityUtil {
    public static Long getCurrentUserId() {
        // 从 RequestContext 获取 X-User-Id
    }
    
    public static String getCurrentUsername() {
        // 从 RequestContext 获取 X-Username
    }
}
```

---

## 五、common-ai-starter

```java
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Import(AiAutoConfiguration.class)
public @interface EnableAi {
}

@Configuration
public class AiAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    public DashScopeChatClient dashScopeChatClient() { ... }
}
```

---

## 六、common-swagger

```java
@Configuration
public class SwaggerAutoConfiguration {
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("Spring Cloud Framework API")
                .version("1.0.0"));
    }
}
```

---

## 七、模块依赖关系

```
common-core         ← 所有模块依赖（基础工具）
    ↑
common-feign        ← 需要 Feign 调用的模块依赖
    ↑
common-security     ← Auth、Gateway、业务模块依赖
    ↑
common-ai-starter   ← 仅 AI 模块依赖
    ↑
common-swagger      ← 需要 API 文档的模块依赖
```

---

## 八、关键注意事项

1. **spring.factories**：各子模块通过 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 自动装配
2. **@ConfigurationProperties**：JWT 配置从 Nacos 加载，支持动态刷新
3. **RequestContextHolder**：依赖 Servlet 容器，Gateway（WebFlux）需注意兼容性
4. **异常体系**：`BusinessException` 继承 `RuntimeException`，由全局异常处理器统一捕获
5. **循环依赖**：各子模块之间无循环依赖，保持单向依赖
