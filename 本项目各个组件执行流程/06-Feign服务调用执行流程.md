# Feign 服务调用执行流程详解

> Spring Cloud OpenFeign | 声明式 HTTP 客户端

---

## 一、角色定位

Feign 是微服务间调用的核心组件，通过声明式接口实现服务间通信。

| 职责 | 说明 |
|------|------|
| **声明式调用** | 接口 + 注解即可定义远程调用 |
| **负载均衡** | 集成 Spring Cloud LoadBalancer |
| **服务发现** | 通过 Nacos 解析服务名到实际地址 |
| **请求透传** | `FeignAuthRequestInterceptor` 自动传递用户上下文 |
| **统一异常处理** | `FeignErrorDecoder` 解析远端异常 |

---

## 二、调用全流程

```mermaid
sequenceDiagram
    participant Caller as 调用方 Service
    participant FeignProxy as Feign 动态代理
    participant Interceptor as FeignAuthRequestInterceptor
    participant Decoder as FeignErrorDecoder
    participant LB as LoadBalancer
    participant Nacos as Nacos
    participant Callee as 被调用方 Service

    Caller->>FeignProxy: goodsFeignClient.getGoodsById(id)
    FeignProxy->>Interceptor: apply(template)
    Interceptor->>Interceptor: 从 RequestContext 获取 X-User-Id
    Interceptor->>FeignProxy: 添加 Header 到请求模板
    
    FeignProxy->>LB: 获取服务实例
    LB->>Nacos: 查询 spring-cloud-framework-service-goods 实例列表
    Nacos-->>LB: [instance1:8084, instance2:8084]
    LB->>LB: 轮询选择 instance1
    LB-->>FeignProxy: 目标地址: 192.168.1.10:8084
    
    FeignProxy->>Callee: HTTP GET /goods/internal/getGoodsById?id=1
    Note over FeignProxy,Callee: Header 包含 X-User-Id, X-Username
    
    Callee-->>FeignProxy: 响应
    
    alt 响应正常
        FeignProxy-->>Caller: Result<Goods>
    else 响应异常
        FeignProxy->>Decoder: decode(methodKey, response)
        Decoder->>Decoder: 解析异常信息
        Decoder-->>FeignProxy: 抛出 BusinessException
        FeignProxy-->>Caller: 异常
    end
```

---

## 三、关键组件

### 3.1 Feign 接口定义

**Auth 调用 User 服务：**
```java
@FeignClient(name = "spring-cloud-framework-service-user", path = "/user")
public interface UserFeignClient {
    @GetMapping("/internal/getByUsername")
    Result<Map<String, Object>> getByUsername(@RequestParam("username") String username);
}
```

**Order 调用 Goods 服务：**
```java
@FeignClient(name = "spring-cloud-framework-service-goods", path = "/goods")
public interface GoodsFeignClient {
    @GetMapping("/internal/getGoodsById")
    Result<Goods> getGoodsById(@RequestParam("id") Long id);
}
```

**Order 调用 User 服务：**
```java
@FeignClient(name = "spring-cloud-framework-service-user", path = "/user")
public interface UserFeignClient {
    @GetMapping("/internal/getUserById")
    Result<Map<String, Object>> getUserById(@RequestParam("id") Long id);
}
```

### 3.2 服务调用关系图

```
spring-cloud-framework-auth
    └── Feign → spring-cloud-framework-service-user

spring-cloud-framework-service-order
    ├── Feign → spring-cloud-framework-service-goods
    └── Feign → spring-cloud-framework-service-user
```

### 3.3 请求拦截器（FeignAuthRequestInterceptor）

```java
public class FeignAuthRequestInterceptor implements RequestInterceptor {
    @Override
    public void apply(RequestTemplate template) {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes) {
            HttpServletRequest request = 
                ((ServletRequestAttributes) attributes).getRequest();
            String userId = request.getHeader("X-User-Id");
            if (userId != null) {
                template.header("X-User-Id", userId);
                template.header("X-Username", request.getHeader("X-Username"));
            }
        }
    }
}
```

### 3.4 错误解码器（FeignErrorDecoder）

```java
public class FeignErrorDecoder implements ErrorDecoder {
    @Override
    public Exception decode(String methodKey, Response response) {
        // 解析远端返回的异常信息，转换为本地 BusinessException
        try {
            String body = Util.toString(response.body().asReader(StandardCharsets.UTF_8));
            // 解析 JSON 获取 errorCode 和 message
            return new BusinessException(errorCode, message);
        } catch (Exception e) {
            return new BusinessException("远程服务调用异常");
        }
    }
}
```

---

## 四、超时与重试配置

```yaml
# Nacos common-config.yml
spring:
  cloud:
    openfeign:
      client:
        config:
          default:
            connect-timeout: 5000    # 连接超时 5 秒
            read-timeout: 10000      # 读取超时 10 秒
      compression:
        request:
          enabled: true              # 请求 GZip 压缩
        response:
          enabled: true              # 响应 GZip 压缩
```

---

## 五、Feign 自动配置

```java
// FeignAutoConfiguration.java
@Configuration
public class FeignAutoConfiguration {
    
    @Bean
    public FeignAuthRequestInterceptor feignAuthRequestInterceptor() {
        return new FeignAuthRequestInterceptor();
    }
    
    @Bean
    public FeignErrorDecoder feignErrorDecoder() {
        return new FeignErrorDecoder();
    }
}
```

通过 `spring.factories` 或 `@AutoConfiguration` 自动装配，引入 `common-feign` 模块即生效。

---

## 六、关键注意事项

1. **内部接口隔离**：Feign 调用的接口路径使用 `/internal/` 前缀，与对外 API 区分
2. **超时配置**：连接超时 5 秒 + 读取超时 10 秒，长耗时操作需调整
3. **用户上下文传递**：依赖 `RequestContextHolder`，需确保在请求线程内调用
4. **异常统一处理**：`FeignErrorDecoder` 将远端异常转为本地 `BusinessException`
5. **GZip 压缩**：请求和响应均开启压缩，减少网络传输量
6. **Sentinel 集成**：当前未配置 Feign fallback，后续可通过 `fallbackFactory` 实现降级
