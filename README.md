# Spring Cloud Framework Parent 项目启动详细流程

> **文档版本**: v2.0 | **最后更新**: 2026-07-14
> **技术栈**: Spring Boot 3.2.5 + Spring Cloud 2023.0.1 + Spring Cloud Alibaba 2023.0.1.0

---

## 目录

1. [前置环境要求](#1-前置环境要求)
2. [项目结构概览](#2-项目结构概览)
3. [基础设施启动](#3-基础设施启动)
4. [Nacos 配置导入](#4-nacos-配置导入)
5. [数据库初始化](#5-数据库初始化)
6. [后端服务启动](#6-后端服务启动)
7. [Spring Boot Admin 监控](#7-spring-boot-admin-监控)
8. [Zipkin 链路追踪](#8-zipkin-链路追踪)
9. [前端启动](#9-前端启动)
10. [完整启动顺序总结](#10-完整启动顺序总结)
11. [验证清单](#11-验证清单)
12. [常见问题排查](#12-常见问题排查)
13. [附录：环境变量汇总](#13-附录环境变量汇总)

---

## 1. 前置环境要求

### 1.1 基础软件

| 组件 | 最低版本 | 说明 |
|------|---------|------|
| JDK | 17+ | `maven.compiler.source=17` |
| Maven | 3.6+ | 构建工具 |
| Node.js | 18+ | 前端 |
| MySQL | 8.0+ | 4 个独立数据库 |
| Redis | 7.x | 缓存 + Token 黑名单 |
| Nacos | 2.x | 注册中心 + 配置中心 |
| Zipkin | 2.x | 链路追踪（可选） |
| Qdrant | 1.x | 向量数据库（仅 AI 模块，可选） |

### 1.2 版本对应关系

| Spring Boot | Spring Cloud | Spring Cloud Alibaba | Nacos Client |
|-------------|-------------|----------------------|--------------|
| 3.2.5 | 2023.0.1 | 2023.0.1.0 | 2.3.x |
| 3.3.x | 2023.0.3 | 2023.0.1.3 | 2.3.x |

### 1.3 端口规划

| 组件 | 端口 | 用途 |
|------|------|------|
| Nacos | 8848 / 9848 / 9849 | HTTP 控制台 / gRPC Client / gRPC Server |
| MySQL | 3306 | 关系数据库 |
| Redis | 6379 | 缓存 + Token 黑名单 |
| Zipkin | 9411 | 链路追踪（MySQL 存储） |
| Qdrant | 6333 / 6334 | 向量数据库 HTTP / gRPC（API Key: `spring123`） |
| **Gateway** | **8080** | API 网关（统一入口） |
| **Auth** | **8081** | 认证服务 |
| **User** | **8082** | 用户服务（RBAC） |
| **Goods** | **8084** | 商品服务 |
| **Order** | **8085** | 订单服务 |
| **AI** | **8086** | AI 智能服务 |
| **Monitor** | **9090** | Spring Boot Admin 监控 |
| **Admin Vue** | **3000** | 前端管理界面 |

---

## 2. 项目结构概览

```
spring-cloud-framework-parent/
├── pom.xml                              # 父 POM，统一依赖与版本管理
├── spring-cloud-framework-common/       # 公共模块（聚合）
│   ├── common-core/                     #   Result、BaseEntity、全局异常
│   ├── common-security/                 #   JWT 工具、权限注解
│   ├── common-feign/                    #   Feign 拦截器、解码器
│   ├── common-swagger/                  #   Knife4j 接口文档
│   └── common-ai-starter/               #   AI 自动配置骨架
├── spring-cloud-framework-gateway/      # 网关 :8080
├── spring-cloud-framework-auth/         # 认证 :8081
├── spring-cloud-framework-service-user/ # 用户 :8082
├── spring-cloud-framework-service-goods/# 商品 :8084
├── spring-cloud-framework-service-order/# 订单 :8085
├── spring-cloud-framework-service-ai/   # AI :8086
├── spring-cloud-framework-monitor/      # SBA :9090
├── spring-cloud-framework-admin-vue/    # Vue 3 前端 :3000
├── config/nacos/                        # Nacos 配置导出文件
└── sql/                                 # 数据库初始化脚本
```

### 服务间调用关系

```mermaid
graph TD
    Client[前端 :3000] -->|Vite Proxy /api| Gateway[Gateway :8080]
    Gateway --> Auth[Auth :8081]
    Gateway --> User[User :8082]
    Gateway --> Goods[Goods :8084]
    Gateway --> Order[Order :8085]
    Gateway --> AI[AI :8086]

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

    Gateway -- Span 上报 --> Zipkin
    Auth -- Span 上报 --> Zipkin
    User -- Span 上报 --> Zipkin
    Goods -- Span 上报 --> Zipkin
    Order -- Span 上报 --> Zipkin
    AI -- Span 上报 --> Zipkin
```

---

## 3. 基础设施启动

### 3.1 启动 Nacos Server

**Nacos** 是所有微服务通信的基础，必须最先启动。

```bash
# Windows（nacos/bin 目录下）
startup.cmd -m standalone

# Linux/macOS
sh startup.sh -m standalone

# Docker（推荐）
docker run -d \
  --name nacos \
  --restart unless-stopped \
  -p 8848:8848 \
  -p 9848:9848 \
  -p 9849:9849 \
  -v D:/java-software/docker-data/nacos-data:/home/nacos/data \
  -e MODE=standalone \
  -e PREFER_HOST_MODE=hostname \
  -e NACOS_AUTH_ENABLE=true \
  -e NACOS_AUTH_IDENTITY_KEY=serverIdentity \
  -e NACOS_AUTH_IDENTITY_VALUE=security \
  -e NACOS_AUTH_TOKEN=VGhlU2VjcmV0S2V5Rm9yTkFDT1NBdXRoVG9rZW5OQUNPUzIwMjQ= \
  nacos/nacos-server:v2.3.2
```

**Docker 参数说明**：

| 参数 | 说明 |
|------|------|
| `--restart unless-stopped` | 容器异常退出或 Docker 重启时自动启动 |
| `-p 9849:9849` | gRPC Server 端口（Nacos 2.x 集群通信需要） |
| `-v .../nacos-data:/home/nacos/data` | 持久化 Nacos 数据（配置、服务注册信息） |
| `MODE=standalone` | 单机模式 |
| `PREFER_HOST_MODE=hostname` | 服务注册使用 hostname 而非 IP |
| `NACOS_AUTH_ENABLE=true` | 开启认证 |
| `NACOS_AUTH_TOKEN` | JWT 签名密钥（Base64 编码，生产环境务必更换） |

**验证**：访问 `http://127.0.0.1:8848/nacos`，默认用户名/密码 `nacos/nacos`。

> **Nacos 认证说明**：项目 bootstrap.yml 配置了 `username: ${NACOS_USERNAME:nacos}` / `password: ${NACOS_PASSWORD:nacos}`。以上 Docker 启动参数已开启认证，确保凭据匹配。

### 3.2 启动 MySQL

```bash
# Windows
net start MySQL80

# Linux
systemctl start mysqld

# Docker（推荐）
docker run -d \
  --name spring-ai-mysql \
  --restart unless-stopped \
  -p 3306:3306 \
  -e MYSQL_ROOT_PASSWORD=root123 \
  -e MYSQL_DATABASE=spring_ai_db \
  -v D:/java-software/docker-data/mysql8.0-data:/var/lib/mysql \
  -v ./sql/init.sql:/docker-entrypoint-initdb.d/init.sql \
  mysql:8.0 \
  --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci
```

**Docker 参数说明**：

| 参数 | 说明 |
|------|------|
| `MYSQL_ROOT_PASSWORD=root123` | root 密码 |
| `MYSQL_DATABASE=spring_ai_db` | 容器启动时自动创建初始数据库 |
| `-v .../mysql8.0-data:/var/lib/mysql` | 持久化数据库文件到宿主机 |
| `-v ./sql/init.sql:/docker-entrypoint-initdb.d/init.sql` | 首次启动自动执行初始化 SQL |
| `--character-set-server=utf8mb4` | 字符集 utf8mb4（支持 emoji） |
| `--collation-server=utf8mb4_unicode_ci` | 排序规则 |

> **注意**：`docker-entrypoint-initdb.d` 中的脚本仅在数据库首次初始化时执行。如果数据目录已有数据，脚本不会重新执行。建议数据库初始化时手动执行 `sql/` 下的 4 个脚本。

**验证**：`mysql -h 127.0.0.1 -u root -proot123`

### 3.3 启动 Redis

```bash
# Windows
redis-server.exe redis.windows.conf

# Linux
systemctl start redis

# Docker（推荐）
docker run -d \
  --name spring-ai-redis \
  --restart unless-stopped \
  -p 6379:6379 \
  -v D:/java-software/docker-data/redis-data:/data \
  redis:7-alpine \
  redis-server --appendonly yes --requirepass spring123
```

**Docker 参数说明**：

| 参数 | 说明 |
|------|------|
| `redis:7-alpine` | 使用 Alpine 精简镜像，体积小 |
| `--appendonly yes` | 开启 AOF 持久化 |
| `--requirepass spring123` | 访问密码 |
| `-v .../redis-data:/data` | 持久化 RDB/AOF 文件到宿主机 |

**验证**：`redis-cli -h 127.0.0.1 -p 6379 -a spring123 ping` → 应返回 `PONG`

### 3.4 启动 Zipkin Server（可选）

Zipkin 用于分布式链路追踪。**不启动不影响核心业务功能。**

```bash
# Java 直接启动
curl -sSL https://zipkin.io/quickstart.sh | bash -s
java -jar zipkin.jar

# Docker（推荐，使用 MySQL 存储）
# 先删除旧容器（如有）
docker stop zipkin 2>nul & docker rm zipkin 2>nul

docker run -d \
  --name zipkin \
  --restart unless-stopped \
  -p 9411:9411 \
  -v D:/java-software/docker-data/zipkin-data:/zipkin-data \
  -e STORAGE_TYPE=mysql \
  -e MYSQL_HOST=host.docker.internal \
  -e MYSQL_TCP_PORT=3306 \
  -e MYSQL_USER=root \
  -e MYSQL_PASS=root123 \
  -e MYSQL_DB=zipkin \
  -e MYSQL_USE_SSL=false \
  openzipkin/zipkin:latest
```

**Docker 参数说明**：

| 参数 | 说明 |
|------|------|
| `STORAGE_TYPE=mysql` | 使用 MySQL 持久化 Span 数据（默认内存模式重启丢失） |
| `MYSQL_HOST=host.docker.internal` | Docker 容器访问宿主机 MySQL（Windows/Mac 适用） |
| `MYSQL_DB=zipkin` | Zipkin 使用的数据库（需手动创建 `CREATE DATABASE zipkin`） |
| `-v .../zipkin-data:/zipkin-data` | 持久化本地缓存数据 |

> **前置条件**：使用 MySQL 存储前，需先创建 `zipkin` 数据库：
> ```bash
> mysql -h 127.0.0.1 -u root -proot123 -e "CREATE DATABASE IF NOT EXISTS zipkin DEFAULT CHARACTER SET utf8mb4"
> ```

**验证**：访问 `http://127.0.0.1:9411`，应看到 Zipkin UI。

#### Zipkin 依赖与配置

所有 6 个业务服务均引入链路追踪依赖：

```xml
<!-- Micrometer Tracing Bridge（Brave 实现） -->
<dependency>
    <groupId>io.micrometer</groupId>
    <artifactId>micrometer-tracing-bridge-brave</artifactId>
</dependency>
<!-- Zipkin Reporter -->
<dependency>
    <groupId>io.zipkin.reporter2</groupId>
    <artifactId>zipkin-reporter-brave</artifactId>
</dependency>
```

Zipkin 地址通过 Nacos 共享配置 `datasource-config.yml` 统一下发：

```yaml
spring:
  zipkin:
    base-url: ${ZIPKIN_URL:http://127.0.0.1:9411}
    sender:
      type: web   # HTTP 方式上报 Span
```

> Spring Cloud 2022.x 起已移除 Sleuth，本项目使用 **Micrometer Tracing + Brave** 替代。TraceId/SpanId 的生成和传播由自动配置处理，无需额外代码。

### 3.5 启动 Qdrant（可选，仅 AI 模块）

```bash
# Docker（推荐）
docker run -d \
  --name spring-ai-qdrant \
  --restart unless-stopped \
  -p 6333:6333 \
  -p 6334:6334 \
  -v D:/java-software/docker-data/Qdrant-data:/qdrant/storage \
  -e QDRANT__SERVICE__GRPC_PORT=6334 \
  -e QDRANT__SERVICE__ENABLE_API_KEY=true \
  -e QDRANT__SERVICE__API_KEY=spring123 \
  qdrant/qdrant:v1.9.0
```

**Docker 参数说明**：

| 参数 | 说明 |
|------|------|
| `QDRANT__SERVICE__GRPC_PORT=6334` | gRPC 端口 |
| `QDRANT__SERVICE__ENABLE_API_KEY=true` | 开启 API Key 认证 |
| `QDRANT__SERVICE__API_KEY=spring123` | API Key 密码 |
| `-v .../Qdrant-data:/qdrant/storage` | 持久化向量数据 |

> 仅 AI 模块的 RAG 知识库功能需要。基础对话功能不依赖。API Key 需在 AI 模块配置中对应设置。

---

## 4. Nacos 配置导入

### 4.1 配置列表

`config/nacos/` 目录下共 **9 个配置文件**：

| Data ID | 类型 | 内容 | 引用方 |
|---------|------|------|--------|
| `common-config.yml` | 共享 | JWT 密钥、Feign 超时、业务开关 | 所有服务 |
| `datasource-config.yml` | 共享 | MySQL/Redis/Zipkin 连接、SBA Client | 业务服务 |
| `spring-cloud-framework-gateway.yml` | 专属 | 路由规则、白名单、限流 | Gateway |
| `spring-cloud-framework-auth.yml` | 专属 | 登录失败限制、验证码开关 | Auth |
| `spring-cloud-framework-service-user.yml` | 专属 | User 数据源、MyBatis-Plus | User |
| `spring-cloud-framework-service-goods.yml` | 专属 | Goods 数据源、Redis 缓存 | Goods |
| `spring-cloud-framework-service-order.yml` | 专属 | Order 数据源 | Order |
| `spring-cloud-framework-service-ai.yml` | 专属 | AI 数据源、DashScope API Key | AI |
| `spring-cloud-framework-monitor.yml` | 专属 | SBA 监控周期、告警 | Monitor |

### 4.2 各服务配置加载关系

每个服务 `bootstrap.yml` 声明加载哪些 Nacos 配置：

| 服务 | common-config | datasource-config | 专属配置 |
|------|:---:|:---:|:---:|
| Gateway | ✅ | ❌ | gateway.yml |
| Auth | ✅ | ❌ | auth.yml |
| User | ✅ | ✅ | service-user.yml |
| Goods | ✅ | ✅ | service-goods.yml |
| Order | ✅ | ✅ | service-order.yml |
| AI | ✅ | ✅ | service-ai.yml |
| Monitor | ✅ | ❌ | monitor.yml |

> Gateway 和 Auth 不加载 `datasource-config.yml`（它们不用数据库），但本地 `application.yml` 中手动配置了 management 端点。

### 4.3 一键导入

```powershell
# PowerShell（Windows 推荐）
.\nacos-import.ps1
```

脚本自动连接 Nacos、获取 Token、遍历 9 个 yml 文件逐一导入。预期输出：

```
Connecting to Nacos...
Nacos connected OK
  [OK] common-config.yml
  [OK] datasource-config.yml
  ...
===== Import Complete: OK=9  FAIL=0  TOTAL=9 =====
```

**手动导入**：登录 Nacos 控制台 → 配置管理 → 配置列表 → 新建配置，依次填入 Data ID / Group (`DEFAULT_GROUP`) / YAML 内容。

---

## 5. 数据库初始化

### 5.1 数据库清单（每个服务独立数据库）

| 数据库 | 对应服务 | 初始化脚本 |
|--------|---------|-----------|
| `framework_user` | User (:8082) | `sql/init-user.sql` |
| `framework_goods` | Goods (:8084) | `sql/init-goods.sql` |
| `framework_order` | Order (:8085) | `sql/init-order.sql` |
| `framework_ai` | AI (:8086) | `sql/init-ai.sql` |

### 5.2 执行初始化

```bash
mysql -h 127.0.0.1 -u root -proot123 < sql/init-user.sql
mysql -h 127.0.0.1 -u root -proot123 < sql/init-goods.sql
mysql -h 127.0.0.1 -u root -proot123 < sql/init-order.sql
mysql -h 127.0.0.1 -u root -proot123 < sql/init-ai.sql
```

### 5.3 默认账号

| 账号 | 密码 | 角色 | 权限 |
|------|------|------|------|
| `admin` | `admin123` | admin（超级管理员） | 全部菜单和功能 |
| 其他 | — | user（普通用户） | 基础查看权限 |

---

## 6. 后端服务启动

### 6.1 Maven 编译（首次或公共模块变更后）

```bash
mvn clean install -DskipTests
```

### 6.2 启动顺序（重要）

```
1. Gateway (:8080)  ← 统一入口，最先启动
2. Auth (:8081)     ← 登录认证
3. User (:8082)     ← Auth 通过 Feign 调用
4. Goods (:8084)    ← Order 通过 Feign 调用
5. Order (:8085)    ← 依赖 Goods + User
6. AI (:8086)       ← 依赖 User
7. Monitor (:9090)  ← 最后启动，监控所有服务
```

### 6.3 各模块启动命令

**方式一：Maven 命令（推荐）**

```bash
# Terminal 1: Gateway
cd spring-cloud-framework-gateway && mvn spring-boot:run

# Terminal 2: Auth
cd spring-cloud-framework-auth && mvn spring-boot:run

# Terminal 3~6: User / Goods / Order / AI
cd spring-cloud-framework-service-user && mvn spring-boot:run
cd spring-cloud-framework-service-goods && mvn spring-boot:run
cd spring-cloud-framework-service-order && mvn spring-boot:run
cd spring-cloud-framework-service-ai && mvn spring-boot:run

# Terminal 7: Monitor
cd spring-cloud-framework-monitor && mvn spring-boot:run
```

**方式二：IDE 直接运行**

在 IntelliJ IDEA 中依次运行各 `*Application.java`：
- `GatewayApplication` → `AuthApplication` → `UserServiceApplication` → `GoodsServiceApplication` → `OrderServiceApplication` → `AiServiceApplication` → `MonitorApplication`

### 6.4 启动类信息

| 服务 | 启动类 | 包路径 | 特殊注解 |
|------|--------|--------|---------|
| Gateway | `GatewayApplication` | `com.framework.gateway` | `@EnableDiscoveryClient`，排除 DataSource |
| Auth | `AuthApplication` | `com.framework.auth` | `@EnableDiscoveryClient` + `@EnableFeignClients`，排除 DataSource |
| User | `UserServiceApplication` | `com.framework.user` | `@EnableDiscoveryClient` + `@EnableFeignClients` |
| Goods | `GoodsServiceApplication` | `com.framework.goods` | `@EnableDiscoveryClient` + `@EnableFeignClients` |
| Order | `OrderServiceApplication` | `com.framework.order` | `@EnableDiscoveryClient` + `@EnableFeignClients` |
| AI | `AiServiceApplication` | `com.framework.ai` | `@EnableDiscoveryClient` + `@EnableFeignClients` |
| Monitor | `MonitorApplication` | `com.framework.monitor` | `@EnableDiscoveryClient` + `@EnableAdminServer` |

### 6.5 配置加载流程

每个服务启动时的配置加载顺序（优先级从低到高）：

```mermaid
sequenceDiagram
    participant S as 服务进程
    participant B as bootstrap.yml
    participant N as Nacos Server
    participant A as application.yml

    S->>B: 1. 加载 bootstrap.yml
    Note over S,B: spring.application.name<br/>spring.cloud.nacos.*

    S->>N: 2. 连接 Nacos
    Note over S,N: 使用 bootstrap.yml 中的地址和认证

    S->>N: 3. 拉取 shared-configs
    Note over S,N: common-config.yml<br/>datasource-config.yml

    S->>N: 4. 拉取专属配置
    Note over S,N: 如 service-user.yml

    S->>A: 5. 加载 application.yml
    Note over S,A: server.port<br/>spring.profiles.active

    Note over S: 优先级: 环境变量 > Nacos 配置 > application.yml
```

### 6.6 启动成功标志

每个服务启动后应看到关键日志：

```
# Nacos 注册成功
Registering service with nacos: spring-cloud-framework-xxx

# Nacos 配置加载（NacosConfigLogger 输出）
====== Nacos 配置加载完成 ======
spring.cloud.nacos.discovery.server-addr = 127.0.0.1:8848
spring.zipkin.base-url = http://127.0.0.1:9411
...

# Spring Boot Admin 注册成功
Application registered as xxx

# 端口监听
Tomcat started on port(s): 8xxx
```

---

## 7. Spring Boot Admin 监控

### 7.1 架构

```mermaid
graph LR
    subgraph "SBA Server :9090"
        Monitor[Monitor 监控看板]
    end

    Gateway[Gateway :8080] -->|注册+健康上报| Monitor
    Auth[Auth :8081] -->|注册+健康上报| Monitor
    User[User :8082] -->|注册+健康上报| Monitor
    Goods[Goods :8084] -->|注册+健康上报| Monitor
    Order[Order :8085] -->|注册+健康上报| Monitor
    AI[AI :8086] -->|注册+健康上报| Monitor

    Monitor -.->|服务发现| Nacos[Nacos :8848]
```

### 7.2 Server 端（Monitor）

`@EnableAdminServer` 注解启用 SBA Server：

```java
@SpringBootApplication
@EnableDiscoveryClient
@EnableAdminServer
public class MonitorApplication { ... }
```

Nacos 专属配置 `spring-cloud-framework-monitor.yml`：

```yaml
spring.boot.admin:
  context-path: /
  monitor:
    period: 10000           # 采集间隔 10s
    status-lifetime: 10000
    info-lifetime: 10000
  notify:
    mail:
      enabled: false        # 邮件告警默认关闭
```

### 7.3 Client 端（各业务服务）

通过 Nacos 共享配置 `datasource-config.yml` 统一配置（Gateway/Auth 在本地 `application.yml` 中手动配置）：

```yaml
management:
  endpoints:
    web:
      exposure:
        include: '*'
  endpoint:
    health:
      show-details: always
    logfile:
      external-file: ${logging.file.name}

spring.boot.admin.client:
  url: http://127.0.0.1:9090
  instance:
    prefer-ip: true
```

### 7.4 监控看板功能

访问 `http://127.0.0.1:9090` 可查看：

| 功能 | 说明 |
|------|------|
| **应用墙** | 所有服务状态概览（UP/DOWN） |
| **详情页** | 健康状态、内存/线程/GC 指标 |
| **日志查看** | 在线查看各服务日志文件 |
| **日志级别** | 在线调整 Logger 级别，无需重启 |
| **环境变量** | 查看配置信息和环境变量 |
| **JVM 指标** | 堆内存、线程数、类加载数 |
| **映射** | 查看 `@RequestMapping` 注册的接口 |

### 7.5 各服务日志文件

| 服务 | 日志路径 |
|------|---------|
| Gateway | `./logs/gateway.log` |
| Auth | `./logs/auth.log` |
| User | `./logs/service-user.log` |
| Goods | `./logs/service-goods.log` |
| Order | `./logs/service-order.log` |
| AI | `./logs/service-ai.log` |

---

## 8. Zipkin 链路追踪

### 8.1 追踪流程

```mermaid
sequenceDiagram
    participant C as 前端
    participant GW as Gateway :8080
    participant A as Auth :8081
    participant U as User :8082
    participant Z as Zipkin :9411

    C->>GW: GET /user/info
    Note over GW: 生成 TraceId + SpanId
    GW->>A: 透传 TraceId（请求头）
    Note over A: 继承 TraceId，新 SpanId
    A->>U: Feign 透传 TraceId
    Note over U: 继承 TraceId，新 SpanId

    GW-->>Z: 上报 Span
    A-->>Z: 上报 Span
    U-->>Z: 上报 Span
```

### 8.2 TraceId 传播机制

- **HTTP 请求头**：`X-B3-TraceId`、`X-B3-SpanId`（Brave 格式）
- **Gateway 入口**：首次进入时 Micrometer Tracing 自动生成 TraceId
- **Feign 调用**：`common-feign` 拦截器自动将 TraceId 注入下游请求头
- **日志关联**：各服务日志自动包含 TraceId/SpanId

### 8.3 查看链路

1. 访问 `http://127.0.0.1:9411`
2. 点击 **"Run Query"** 查询追踪数据
3. 点击某条 Trace 查看完整调用链
4. 可查看每个 Span 的耗时、服务名、HTTP 方法/路径

---

## 9. 前端启动

### 9.1 安装与启动

```bash
cd spring-cloud-framework-admin-vue
npm install
npm run dev
```

访问 `http://localhost:3000`

### 9.2 Vite 代理配置

前端 `/api` 请求自动代理到 Gateway：

```javascript
// vite.config.js
server: {
  port: 3000,
  proxy: {
    '/api': {
      target: 'http://127.0.0.1:8080',  // Gateway
      changeOrigin: true,
      rewrite: (path) => path.replace(/^\/api/, '')
    }
  }
}
```

### 9.3 登录验证

1. 访问 `http://localhost:3000` → 自动跳转登录页
2. 默认管理员账号：`admin` / `admin123`
3. 登录成功进入仪表盘，左侧菜单根据角色权限展示

---

## 10. 完整启动顺序总结

### 10.1 首次初始化（仅一次）

```
1. 启动基础设施
   ├── Nacos (:8848)
   ├── MySQL (:3306) → 创建 zipkin 数据库
   ├── Redis (:6379)
   ├── Zipkin (:9411) [可选]
   └── Qdrant (:6333) [可选]

2. 导入 Nacos 配置
   └── .\nacos-import.ps1

3. 初始化数据库
   ├── mysql < sql/init-user.sql
   ├── mysql < sql/init-goods.sql
   ├── mysql < sql/init-order.sql
   └── mysql < sql/init-ai.sql

4. Maven 编译
   └── mvn clean install -DskipTests
```

### 10.2 日常启动

```
后端（严格按此顺序）：
├── 1. Gateway (:8080)
├── 2. Auth (:8081)
├── 3. User (:8082)
├── 4. Goods (:8084)
├── 5. Order (:8085)
├── 6. AI (:8086)
└── 7. Monitor (:9090)

前端：
└── npm run dev (:3000)
```

---

## 11. 验证清单

服务全部启动后，逐项验证：

| # | 验证项 | 操作 | 预期结果 |
|---|--------|------|---------|
| 1 | Nacos 注册 | `http://127.0.0.1:8848/nacos` → 服务管理 → 服务列表 | 7 个服务均为"健康实例" |
| 2 | Nacos 配置 | 配置管理 → 配置列表 | 9 条配置记录 |
| 3 | SBA 监控 | `http://127.0.0.1:9090` | 7 个服务状态为 UP（绿色） |
| 4 | SBA 日志 | SBA → 选择服务 → Logging | 可查看日志内容 |
| 5 | Zipkin | `http://127.0.0.1:9411` | UI 正常显示 |
| 6 | 前端页面 | `http://localhost:3000` | 跳转登录页 |
| 7 | 登录 | admin / admin123 | 登录成功，进入仪表盘 |
| 8 | Gateway 路由 | `http://127.0.0.1:8080/auth/login` (POST) | 返回 JSON 响应 |
| 9 | 接口文档 | `http://127.0.0.1:8082/doc.html` (以 User 服务为例) | Knife4j 文档页 |
| 10 | 链路追踪 | 登录后访问 Zipkin → Run Query | 能看到 auth/login 的 Trace |

---

## 12. 常见问题排查

### 12.1 Nacos 连接失败

```
ERROR: failed to req API:/nacos/v1/ns/instance after all servers
```

**排查**：
- Nacos 是否启动？访问 `http://127.0.0.1:8848/nacos`
- bootstrap.yml 中 `NACOS_ADDR` 是否正确？
- Nacos 开启认证后，用户名密码是否匹配？

### 12.2 配置加载失败

```
ERROR: [Nacos Config] config handler error, dataId=xxx
```

**排查**：
- Nacos 中是否存在对应 Data ID 的配置？
- Group 是否一致（`DEFAULT_GROUP`）？
- 命名空间是否匹配（默认 `dev`）？

### 12.3 数据库连接失败

```
ERROR: Failed to configure a DataSource: 'url' attribute is not specified
```

**排查**：
- MySQL 是否启动？
- 数据库是否已创建？执行了 `sql/init-*.sql` 吗？
- 检查 Nacos 中服务专属配置的数据源 URL

### 12.4 Redis 连接失败

```
ERROR: Unable to connect to Redis
```

**排查**：
- Redis 是否启动？
- 密码是否为 `spring123`（默认值）？
- 可通过环境变量 `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` 覆盖

### 12.5 Zipkin 未收到数据

- Zipkin Server 是否启动？访问 `http://127.0.0.1:9411`
- Nacos 中 `spring.zipkin.base-url` 配置是否正确？
- 服务启动日志是否有 Zipkin 相关报错？
- Zipkin 采样率默认 0.1（10%），开发环境可设 `management.tracing.sampling.probability=1.0`
- 如果使用 MySQL 存储，确认 `zipkin` 数据库已创建：
  ```bash
  mysql -h 127.0.0.1 -u root -proot123 -e "CREATE DATABASE IF NOT EXISTS zipkin DEFAULT CHARACTER SET utf8mb4"
  ```

### 12.6 SBA 上看不到服务

- Monitor 模块是否最后启动？
- 服务是否注册到 Nacos？
- `management.endpoints.web.exposure.include` 是否设为 `*`？

### 12.7 端口被占用

```
ERROR: Port 8080 is already in use
```

```bash
# Windows 查看端口占用
netstat -ano | findstr :8080

# Linux/macOS
lsof -i :8080
```

---

## 13. 附录：环境变量汇总

所有可通过环境变量覆盖的配置项：

| 环境变量 | 默认值 | 说明 |
|---------|--------|------|
| `NACOS_ADDR` | `127.0.0.1:8848` | Nacos 地址 |
| `NACOS_NAMESPACE` | `dev` | Nacos 命名空间 |
| `NACOS_USERNAME` | `nacos` | Nacos 用户名 |
| `NACOS_PASSWORD` | `nacos` | Nacos 密码 |
| `MYSQL_HOST` | `127.0.0.1` | MySQL 地址 |
| `MYSQL_PORT` | `3306` | MySQL 端口 |
| `MYSQL_USER` | `root` | MySQL 用户名 |
| `MYSQL_PASSWORD` | `root123` | MySQL 密码 |
| `MYSQL_URL` | `jdbc:mysql://.../framework_db` | MySQL JDBC URL |
| `REDIS_HOST` | `127.0.0.1` | Redis 地址 |
| `REDIS_PORT` | `6379` | Redis 端口 |
| `REDIS_PASSWORD` | `spring123` | Redis 密码 |
| `REDIS_DATABASE` | `0` | Redis 数据库编号 |
| `ZIPKIN_URL` | `http://127.0.0.1:9411` | Zipkin Server 地址 |
| `JWT_SECRET` | `framework-jwt-secret-key-...` | JWT 签名密钥（生产必改） |
| `DASHSCOPE_API_KEY` | `your-api-key-here` | 通义千问 API Key |
| `SPRING_PROFILES_ACTIVE` | `dev` | Spring Profile |

### Docker 容器密码汇总

| 组件 | 密码/凭据 | 环境变量 |
|------|----------|---------|
| Nacos | `nacos` / `nacos` | `NACOS_AUTH_TOKEN`（JWT 签名） |
| MySQL | `root` / `root123` | `MYSQL_ROOT_PASSWORD` |
| Redis | `spring123` | `--requirepass` |
| Qdrant | `spring123` | `QDRANT__SERVICE__API_KEY` |

> **安全提醒**：生产环境务必修改 `JWT_SECRET`、数据库密码、Redis 密码等敏感配置，且不要使用默认值。
