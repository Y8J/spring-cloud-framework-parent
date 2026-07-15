# Docker 环境配置说明

> 六个 Docker 容器：Nacos 2.3.2、MySQL 8.0、Redis 7、Qdrant v1.9.0、Sentinel 1.8.8、Zipkin 2.24

---

## 一、docker-compose.yml（推荐）

项目根目录下的 `docker-compose.yml` 已包含全部六个服务，一键启动：

```yaml
version: '3.8'

services:
  # ==================== Nacos 注册/配置中心 ====================
  nacos:
    image: nacos/nacos-server:v2.3.2
    container_name: nacos
    restart: unless-stopped
    ports:
      - "8848:8848"      # HTTP 控制台
      - "9848:9848"      # gRPC Client
      - "9849:9849"      # gRPC Server
    volumes:
      - D:/java-software/docker-data/nacos-data:/home/nacos/data
    environment:
      MODE: standalone
      PREFER_HOST_MODE: hostname
      NACOS_AUTH_ENABLE: "true"
      NACOS_AUTH_IDENTITY_KEY: serverIdentity
      NACOS_AUTH_IDENTITY_VALUE: security
      NACOS_AUTH_TOKEN: VGhlU2VjcmV0S2V5Rm9yTkFDT1NBdXRoVG9rZW5OQUNPUzIwMjQ=
    healthcheck:
      test: ["CMD-SHELL", "curl -f http://localhost:8848/nacos/v1/console/health/readiness || exit 1"]
      interval: 15s
      timeout: 10s
      retries: 10
      start_period: 40s

  # ==================== MySQL 数据库 ====================
  mysql:
    image: mysql:8.0
    container_name: spring-ai-mysql
    restart: unless-stopped
    environment:
      MYSQL_ROOT_PASSWORD: root123
      MYSQL_DATABASE: spring_ai_db
      MYSQL_CHARSET: utf8mb4
      MYSQL_COLLATION: utf8mb4_unicode_ci
    ports:
      - "3306:3306"
    volumes:
      - D:/java-software/docker-data/mysql8.0-data:/var/lib/mysql
      - ./sql/init.sql:/docker-entrypoint-initdb.d/init.sql
    command: --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost"]
      interval: 10s
      timeout: 5s
      retries: 5

  # ==================== Redis 缓存 ====================
  redis:
    image: redis:7-alpine
    container_name: spring-ai-redis
    restart: unless-stopped
    ports:
      - "6379:6379"
    volumes:
      - D:/java-software/docker-data/redis-data:/data
    command: redis-server --appendonly yes --requirepass spring123
    healthcheck:
      test: ["CMD", "redis-cli", "-a", "spring123", "ping"]
      interval: 10s
      timeout: 5s
      retries: 5

  # ==================== Qdrant 向量数据库（AI 模块） ====================
  qdrant:
    image: qdrant/qdrant:v1.9.0
    container_name: spring-ai-qdrant
    restart: unless-stopped
    ports:
      - "6333:6333"      # HTTP/REST API
      - "6334:6334"      # gRPC
    volumes:
      - D:/java-software/docker-data/Qdrant-data:/qdrant/storage
    environment:
      QDRANT__SERVICE__GRPC_PORT: "6334"
      QDRANT__SERVICE__ENABLE_API_KEY: "true"
      QDRANT__SERVICE__API_KEY: spring123
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:6333/health"]
      interval: 10s
      timeout: 5s
      retries: 5

  # ==================== Sentinel Dashboard 流量控制 ====================
  sentinel:
    image: bladex/sentinel-dashboard:1.8.8
    container_name: spring-ai-sentinel
    restart: unless-stopped
    ports:
      - "8858:8858"
    volumes:
      - D:/java-software/docker-data/sentinel-data:/root/logs/csp
    environment:
      SERVER_PORT: "8858"
      SENTINEL_AUTH_USERNAME: sentinel
      SENTINEL_AUTH_PASSWORD: sentinel
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8858/auth/login"]
      interval: 10s
      timeout: 5s
      retries: 5

  # ==================== Zipkin 链路追踪 ====================
  zipkin:
    image: openzipkin/zipkin:2.24
    container_name: zipkin
    restart: unless-stopped
    ports:
      - "9411:9411"
    volumes:
      - D:/java-software/docker-data/zipkin-data:/zipkin-data
    environment:
      STORAGE_TYPE: mysql
      MYSQL_HOST: host.docker.internal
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

> **注意**：以上全部使用宿主机绝对路径（`D:/java-software/docker-data/...`）绑定数据目录，因此无需在 yaml 末尾声明 `volumes:`。

---

## 二、关键参数一览

| 参数       | Nacos                              | MySQL                                | Redis                           | Qdrant                              | Sentinel                           | Zipkin                          |
|------------|------------------------------------|--------------------------------------|---------------------------------|-------------------------------------|------------------------------------|---------------------------------|
| 镜像       | `nacos/nacos-server:v2.3.2`        | `mysql:8.0`                          | `redis:7-alpine`                | `qdrant/qdrant:v1.9.0`              | `bladex/sentinel-dashboard:1.8.8`  | `openzipkin/zipkin:2.24`        |
| 容器名     | `nacos`                            | `spring-ai-mysql`                    | `spring-ai-redis`               | `spring-ai-qdrant`                  | `spring-ai-sentinel`               | `zipkin`                        |
| 端口映射   | `8848` `9848` `9849`               | `3306`                               | `6379`                          | `6333` `6334`                       | `8858`                             | `9411`                          |
| 密码       | `nacos`                            | `root123`                            | `spring123`                     | `spring123`                         | `sentinel`                         | —                               |
| 数据目录   | `nacos-data`                       | `mysql8.0-data`                      | `redis-data`                    | `Qdrant-data`                       | `sentinel-data`                    | `zipkin-data`                   |

---

## 三、组件访问地址

| 组件        | 访问地址                            | 认证方式                                      |
|-------------|-------------------------------------|-----------------------------------------------|
| Nacos       | http://localhost:8848/nacos         | 用户名 `nacos` / 密码 `nacos`                  |
| Sentinel    | http://localhost:8858               | 用户名 `sentinel` / 密码 `sentinel`            |
| Zipkin      | http://localhost:9411               | 无需认证                                       |
| Qdrant Web  | http://localhost:6333/dashboard     | API Key: `spring123`                          |
| MySQL       | `localhost:3306`                    | `root` / `root123`，数据库 `spring_ai_db`      |
| Redis       | `localhost:6379`                    | 密码 `spring123`                               |

---

## 四、docker run 启动命令（备选方案）

如果不使用 `docker-compose`，可逐个执行以下命令。

### 3.1 一行版（直接复制执行）

```bash
# Nacos
docker run -d --name nacos --restart unless-stopped -p 8848:8848 -p 9848:9848 -p 9849:9849 -v D:/java-software/docker-data/nacos-data:/home/nacos/data -e MODE=standalone -e PREFER_HOST_MODE=hostname -e NACOS_AUTH_ENABLE=true -e NACOS_AUTH_IDENTITY_KEY=serverIdentity -e NACOS_AUTH_IDENTITY_VALUE=security -e NACOS_AUTH_TOKEN=VGhlU2VjcmV0S2V5Rm9yTkFDT1NBdXRoVG9rZW5OQUNPUzIwMjQ= nacos/nacos-server:v2.3.2

# MySQL
docker run -d --name spring-ai-mysql --restart unless-stopped -p 3306:3306 -e MYSQL_ROOT_PASSWORD=root123 -e MYSQL_DATABASE=spring_ai_db -v D:/java-software/docker-data/mysql8.0-data:/var/lib/mysql -v ./sql/init.sql:/docker-entrypoint-initdb.d/init.sql mysql:8.0 --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci

# Redis
docker run -d --name spring-ai-redis --restart unless-stopped -p 6379:6379 -v D:/java-software/docker-data/redis-data:/data redis:7-alpine redis-server --appendonly yes --requirepass spring123

# Qdrant
docker run -d --name spring-ai-qdrant --restart unless-stopped -p 6333:6333 -p 6334:6334 -v D:/java-software/docker-data/Qdrant-data:/qdrant/storage -e QDRANT__SERVICE__GRPC_PORT=6334 -e QDRANT__SERVICE__ENABLE_API_KEY=true -e QDRANT__SERVICE__API_KEY=spring123 qdrant/qdrant:v1.9.0

# Sentinel Dashboard
docker run -d --name spring-ai-sentinel --restart unless-stopped -p 8858:8858 -v D:/java-software/docker-data/sentinel-data:/root/logs/csp -e SERVER_PORT=8858 -e SENTINEL_AUTH_USERNAME=sentinel -e SENTINEL_AUTH_PASSWORD=sentinel bladex/sentinel-dashboard:1.8.8

# Zipkin
docker run -d --name zipkin --restart unless-stopped -p 9411:9411 -v D:/java-software/docker-data/zipkin-data:/zipkin-data -e STORAGE_TYPE=mysql -e MYSQL_HOST=host.docker.internal -e MYSQL_TCP_PORT=3306 -e MYSQL_USER=root -e MYSQL_PASS=root123 -e MYSQL_DB=zipkin -e MYSQL_USE_SSL=false openzipkin/zipkin:2.24
```

### 3.2 多行版（方便阅读参数）

**Nacos**
```bash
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

**MySQL**
```bash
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

**Redis**
```bash
docker run -d \
  --name spring-ai-redis \
  --restart unless-stopped \
  -p 6379:6379 \
  -v D:/java-software/docker-data/redis-data:/data \
  redis:7-alpine \
  redis-server --appendonly yes --requirepass spring123
```

**Qdrant**
```bash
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

**Sentinel Dashboard**
```bash
docker run -d \
  --name spring-ai-sentinel \
  --restart unless-stopped \
  -p 8858:8858 \
  -v D:/java-software/docker-data/sentinel-data:/root/logs/csp \
  -e SERVER_PORT=8858 \
  -e SENTINEL_AUTH_USERNAME=sentinel \
  -e SENTINEL_AUTH_PASSWORD=sentinel \
  bladex/sentinel-dashboard:1.8.8
```

**Zipkin**
```bash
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
  openzipkin/zipkin:2.24
```

---

## 五、application.yml 对应配置

容器启动后，各微服务 `application.yml` 需如下配置：

```yaml
spring:
  # ---------- Nacos（注册中心 + 配置中心） ----------
  cloud:
    nacos:
      discovery:
        server-addr: localhost:8848
        namespace: dev
        username: nacos
        password: nacos
      config:
        server-addr: localhost:8848
        namespace: dev
        username: nacos
        password: nacos

  # ---------- MySQL 数据源 ----------
  datasource:
    url: jdbc:mysql://localhost:3306/spring_ai_db?useUnicode=true&characterEncoding=utf-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: root
    password: root123
    driver-class-name: com.mysql.cj.jdbc.Driver
    hikari:
      minimum-idle: 5
      maximum-pool-size: 20
      idle-timeout: 300000
      max-lifetime: 1200000

  # ---------- Redis ----------
  data:
    redis:
      host: localhost
      port: 6379
      password: spring123
      database: 0
      lettuce:
        pool:
          max-active: 20
          max-idle: 10
          min-idle: 5

  # ---------- Qdrant 向量数据库（AI 模块） ----------
  ai:
    vectorstore:
      qdrant:
        host: localhost
        port: 6334           # gRPC 端口，非 HTTP 6333
        use-tls: false
        initialize-schema: true
        api-key: spring123

  # ---------- Sentinel 流量控制 ----------
  cloud:
    sentinel:
      transport:
        dashboard: localhost:8858
        port: 8719
      eager: true

  # ---------- Zipkin 链路追踪 ----------
  zipkin:
    base-url: http://localhost:9411
    sender:
      type: web
  sleuth:
    sampler:
      probability: 1.0      # 开发环境全量采集
```

### 配置项说明

| 配置项                                     | 值                                    | 对应容器参数                          | 备注                              |
|--------------------------------------------|---------------------------------------|---------------------------------------|-----------------------------------|
| `cloud.nacos.discovery.server-addr`        | `localhost:8848`                      | `-p 8848:8848`                        | Nacos 注册中心地址                 |
| `cloud.nacos.config.server-addr`           | `localhost:8848`                      | `-p 8848:8848`                        | Nacos 配置中心地址                 |
| `datasource.url`                           | `jdbc:mysql://localhost:3306/...`      | `-p 3306:3306`                        | JDBC 连接串，参数含义见下方        |
| `datasource.username`                      | `root`                                | MySQL 默认用户                        | —                                 |
| `datasource.password`                      | `root123`                             | `MYSQL_ROOT_PASSWORD=root123`          | root 密码                         |
| `data.redis.host`                          | `localhost`                           | —                                     | —                                 |
| `data.redis.port`                          | `6379`                                | `-p 6379:6379`                        | —                                 |
| `data.redis.password`                      | `spring123`                           | `--requirepass spring123`             | —                                 |
| `ai.vectorstore.qdrant.host`               | `localhost`                           | —                                     | —                                 |
| `ai.vectorstore.qdrant.port`               | `6334`                                | `-p 6334:6334`                        | **gRPC 端口，非 HTTP 6333**        |
| `ai.vectorstore.qdrant.use-tls`            | `false`                               | —                                     | 本地开发关闭 TLS                   |
| `ai.vectorstore.qdrant.initialize-schema`  | `true`                                | —                                     | 自动创建 Collection                |
| `ai.vectorstore.qdrant.api-key`            | `spring123`                           | `QDRANT__SERVICE__API_KEY=spring123`   | —                                 |
| `cloud.sentinel.transport.dashboard`       | `localhost:8858`                      | `-p 8858:8858`                        | Sentinel Dashboard 地址            |
| `cloud.sentinel.transport.port`            | `8719`                                | —                                     | Sentinel 客户端通信端口            |
| `cloud.sentinel.eager`                     | `true`                                | —                                     | 启动时立即注册到 Dashboard         |
| `zipkin.base-url`                          | `http://localhost:9411`               | `-p 9411:9411`                        | Zipkin Server 地址                 |

**MySQL JDBC URL 参数说明：**

| 参数                         | 说明                         |
|------------------------------|------------------------------|
| `useUnicode=true`            | 启用 Unicode 编码             |
| `characterEncoding=utf-8`    | 字符编码 UTF-8                |
| `serverTimezone=Asia/Shanghai` | 时区设为东八区               |
| `useSSL=false`               | 关闭 SSL（本地开发）           |
| `allowPublicKeyRetrieval=true` | MySQL 8.0+ 允许获取公钥       |

---

## 六、常用命令

### 容器管理

```bash
# 启动全部服务
docker-compose up -d

# 仅启动核心（不含 Zipkin、Qdrant）
docker-compose up -d nacos mysql redis sentinel

# 查看运行状态
docker-compose ps

# 查看日志
docker-compose logs -f

# 停止（保留数据卷）
docker-compose down

# 停止并删除数据卷（⚠ 数据丢失）
docker-compose down -v
```

### 容器内连接

```bash
# MySQL 命令行
docker exec -it spring-ai-mysql mysql -uroot -proot123

# Redis CLI（带密码）
docker exec -it spring-ai-redis redis-cli -a spring123

# Redis CLI（先连接再认证，避免密码暴露到 shell 历史）
docker exec -it spring-ai-redis redis-cli
# > AUTH spring123

# Qdrant 容器内
docker exec -it spring-ai-qdrant sh
```

---

## 七、健康验证

```bash
# Nacos
curl http://localhost:8848/nacos/v1/console/health/readiness

# MySQL
docker exec spring-ai-mysql mysqladmin ping -h localhost

# Redis
docker exec spring-ai-redis redis-cli -a spring123 ping

# Qdrant
curl http://localhost:6333/health

# Qdrant Dashboard（浏览器访问）
# http://localhost:6333/dashboard

# Sentinel Dashboard（用户名 sentinel / 密码 sentinel）
# http://localhost:8858

# Zipkin
curl http://localhost:9411/health
```
