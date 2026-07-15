# Sentinel 执行流程详解

> Sentinel 版本：1.8.8 | Dashboard 镜像：bladex/sentinel-dashboard:1.8.8

---

## 一、角色定位

Sentinel 在项目中提供**流量控制**能力，通过 Nacos 持久化规则，Dashboard 可视化管理。

| 功能 | 说明 |
|------|------|
| **流控规则** | 基于 QPS/并发线程数的限流 |
| **降级规则** | 慢调用比例/异常比例/异常数熔断 |
| **热点规则** | 针对特定参数的精细化限流 |
| **系统规则** | 基于 Load/CPU/RT 的自适应保护 |

---

## 二、整体架构

```
┌─────────────────────┐
│  Sentinel Dashboard  │  端口：8858（可视化管理）
│  (Docker 容器)       │  认证：sentinel/sentinel
└──────────┬──────────┘
           │ 规则推送（Dashboard → 客户端，仅内存，重启丢失）
           │
┌──────────┴──────────────────────────────────────┐
│                    Nacos Server                  │
│  存储 Sentinel 规则（持久化，重启不丢失）         │
│  data-id: ${appName}-sentinel-flow-rules         │
└──────────┬──────────────────────────────────────┘
           │ 规则拉取（客户端启动时 / Nacos 变更时）
           │
┌──────────┴──────────────────────────────────────┐
│              6 个微服务（Sentinel Client）        │
│  gateway / auth / user / goods / order / ai      │
└─────────────────────────────────────────────────┘
```

---

## 三、Sentinel 规则加载流程

### 3.1 时序图

```mermaid
sequenceDiagram
    participant App as 微服务
    participant Sentinel as Sentinel Client
    participant Nacos as Nacos Server
    participant Dashboard as Sentinel Dashboard

    App->>App: 启动，加载配置
    Note over App: bootstrap.yml → Nacos common-config.yml
    App->>Sentinel: 初始化 Sentinel（eager: true）
    Sentinel->>Sentinel: 读取 datasource 配置
    Note over Sentinel: data-id, group, namespace, rule-type
    Sentinel->>Nacos: 拉取流控规则
    Note over Nacos: ${appName}-sentinel-flow-rules
    Nacos-->>Sentinel: 返回规则 JSON
    Sentinel->>Sentinel: 加载规则到内存
    Sentinel->>Sentinel: 注册 Nacos 监听器
    App->>Dashboard: 心跳上报（transport.port: 8719）
    Dashboard-->>App: 确认连接
    
    loop Nacos 长轮询
        Nacos-->>Sentinel: 规则变更通知
        Sentinel->>Nacos: 重新拉取规则
        Nacos-->>Sentinel: 新规则 JSON
        Sentinel->>Sentinel: 更新内存中的规则
    end
```

### 3.2 关键配置（Nacos common-config.yml）

```yaml
spring:
  cloud:
    sentinel:
      eager: true                          # 启动时立即初始化
      transport:
        dashboard: 127.0.0.1:8858          # Dashboard 地址
        port: 8719                         # 客户端与 Dashboard 通信端口
      datasource:
        ds:
          nacos:
            server-addr: 127.0.0.1:8848    # Nacos 地址
            namespace: dev
            group-id: DEFAULT_GROUP
            data-id: ${spring.application.name}-sentinel-flow-rules
            data-type: json                # 规则格式
            rule-type: flow                # 规则类型（流控）
            username: nacos
            password: nacos
```

### 3.3 各服务的规则 data-id

| 服务 | 规则 data-id（Nacos 中存储） |
|------|---------------------------|
| gateway | `spring-cloud-framework-gateway-sentinel-flow-rules` |
| auth | `spring-cloud-framework-auth-sentinel-flow-rules` |
| user | `spring-cloud-framework-service-user-sentinel-flow-rules` |
| goods | `spring-cloud-framework-service-goods-sentinel-flow-rules` |
| order | `spring-cloud-framework-service-order-sentinel-flow-rules` |
| ai | `spring-cloud-framework-service-ai-sentinel-flow-rules` |

---

## 四、流控规则执行流程

### 4.1 请求拦截流程

```mermaid
flowchart TD
    A[请求到达] --> B{是否匹配流控规则?}
    B -->|否| C[正常放行]
    B -->|是| D{当前 QPS/线程数}
    D -->|未超阈值| C
    D -->|超过阈值| E[触发流控]
    E --> F{流控效果}
    F -->|快速失败| G[返回 429 Too Many Requests]
    F -->|Warm Up| H[预热期逐步放开]
    F -->|排队等待| I[匀速排队处理]
    
    C --> J[执行业务逻辑]
    J --> K[记录耗时/异常]
    K --> L{触发降级规则?}
    L -->|是| M[熔断，直接返回降级结果]
    L -->|否| N[正常返回]
```

### 4.2 当前项目状态

> **重要**：项目已完成 Sentinel 基础设施搭建，但**尚未在业务代码中实际使用**。具体表现为：

| 检查项 | 状态 |
|--------|------|
| Sentinel 依赖引入（6 个模块） | 已完成 |
| Nacos 数据源配置 | 已完成 |
| Dashboard 部署 | 已完成 |
| `@SentinelResource` 注解 | 未使用 |
| `FlowRule` / `DegradeRule` 硬编码 | 未使用 |
| Feign fallback 配置 | 未配置 |
| Gateway 级限流处理 | 未配置 |
| Nacos 中的规则文件 | 未创建 |

### 4.3 后续接入方式

**方式一：注解方式（推荐）**
```java
@RestController
public class GoodsController {
    
    @GetMapping("/goods/{id}")
    @SentinelResource(
        value = "getGoodsById",
        blockHandler = "getGoodsBlockHandler",
        fallback = "getGoodsFallback"
    )
    public Result<Goods> getGoodsById(@PathVariable Long id) {
        // 业务逻辑
    }
    
    // 流控降级处理方法
    public Result<Goods> getGoodsBlockHandler(Long id, BlockException ex) {
        return Result.error("请求过于频繁，请稍后重试");
    }
    
    // 业务异常降级方法
    public Result<Goods> getGoodsFallback(Long id, Throwable ex) {
        return Result.error("服务暂不可用");
    }
}
```

**方式二：Nacos 动态规则（推荐配合注解使用）**

在 Nacos 中创建 `${appName}-sentinel-flow-rules` 配置文件，内容示例：
```json
[
    {
        "resource": "getGoodsById",
        "grade": 1,
        "count": 100,
        "strategy": 0,
        "controlBehavior": 0
    }
]
```

---

## 五、Gateway 级 Sentinel 配置

Gateway 模块额外引入了 `spring-cloud-alibaba-sentinel-gateway` 适配器。

**接入方式**：
```java
@Configuration
public class SentinelGatewayConfig {
    
    @PostConstruct
    public void init() {
        // 自定义限流异常处理
        BlockRequestHandler handler = (exchange, ex) -> {
            Map<String, Object> result = new HashMap<>();
            result.put("code", 429);
            result.put("message", "请求过于频繁");
            return ServerResponse.status(429)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(result);
        };
        GatewayCallbackManager.setBlockHandler(handler);
    }
}
```

---

## 六、Dashboard 操作流程

### 6.1 访问 Dashboard

```
URL:  http://localhost:8858
用户名: sentinel
密码: sentinel
```

### 6.2 Dashboard 与客户端通信

```mermaid
sequenceDiagram
    participant Dashboard as Dashboard (8858)
    participant Client as 微服务 Client (8719)
    
    Client->>Dashboard: 心跳注册
    Dashboard-->>Client: 确认
    Dashboard->>Client: 查询实时 QPS/RT 等指标
    Client-->>Dashboard: 返回指标数据
    Dashboard->>Dashboard: 渲染监控图表
    
    Note over Dashboard: 用户添加规则
    Dashboard->>Client: 推送规则
    Client->>Client: 规则生效（仅内存）
    Note over Client: 注意：Dashboard 推送的规则<br/>服务重启后丢失<br/>持久化需通过 Nacos
```

---

## 七、Docker 部署配置

```yaml
sentinel:
  image: bladex/sentinel-dashboard:1.8.8
  container_name: spring-ai-sentinel
  ports:
    - "8858:8858"
  volumes:
    - D:/java-software/docker-data/sentinel-data:/root/logs/csp
  environment:
    SERVER_PORT: "8858"
    SENTINEL_AUTH_USERNAME: sentinel
    SENTINEL_AUTH_PASSWORD: sentinel
```

---

## 八、关键注意事项

1. **规则持久化**：Dashboard 推送的规则仅存于内存，服务重启丢失；必须通过 Nacos 配置持久化
2. **客户端端口**：每个服务实例的 `transport.port` 应唯一（默认 8719），同一台机器多实例需区分
3. **eager 模式**：`eager: true` 确保启动时立即加载规则，避免首次请求时才初始化
4. **Gateway 适配**：Gateway 使用 WebFlux，必须使用 `spring-cloud-alibaba-sentinel-gateway` 适配器
5. **Dashboard 存储**：Dashboard 自身规则存储在内存中，重启 Dashboard 后之前添加的规则会丢失
