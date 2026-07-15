# Docker 环境配置说明

> 四个 Docker 容器：MySQL 8.0、Redis 7、Qdrant v1.9.0、Sentinel 1.8.8

---

## docker-compose.yml

```yaml
version: '3.8'

services:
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

  qdrant:
    image: qdrant/qdrant:v1.9.0
    container_name: spring-ai-qdrant
    restart: unless-stopped
    ports:
      - "6333:6333"
      - "6334:6334"
    volumes:
      - D:/java-software/docker-data/Qdrant-data:/qdrant/storage
    environment:
      QDRANT__SERVICE__GRPC_PORT: 6334
      QDRANT__SERVICE__ENABLE_API_KEY: "true"
      QDRANT__SERVICE__API_KEY: spring123
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:6333/health"]
      interval: 10s
      timeout: 5s
      retries: 5

  sentinel:
    image: bladex/sentinel-dashboard:1.8.8
    container_name: spring-ai-sentinel
    restart: unless-stopped
    ports:
      - "8858:8858"
    volumes:
      - D:/java-software/docker-data/sentinel-data:/root/logs/csp
    environment:
      SERVER_PORT: 8858
      SENTINEL_AUTH_USERNAME: sentinel
      SENTINEL_AUTH_PASSWORD: sentinel
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8858/auth/login"]
      interval: 10s
      timeout: 5s
      retries: 5

volumes:
  mysql_data:
  redis_data:
  qdrant_data:
```

> **注意**：以上已改用宿主机绝对路径绑定数据目录，无需再声明 `volumes`。

---

## 关键参数

| 参数 | MySQL | Redis | Qdrant | Sentinel |
|---|---|---|---|---|
| 镜像 | `mysql:8.0` | `redis:7-alpine` | `qdrant/qdrant:v1.9.0` | `bladex/sentinel-dashboard:1.8.8` |
| 容器名 | `spring-ai-mysql` | `spring-ai-redis` | `spring-ai-qdrant` | `spring-ai-sentinel` |
| 端口 | `3306:3306` | `6379:6379` | `6333:6333`、`6334:6334` | `8858:8858` |
| 密码 | `root123` | `spring123` | `spring123` | `sentinel` |
| 持久化 | `D:/java-software/docker-data/mysql8.0-data` | `D:/java-software/docker-data/redis-data` | `D:/java-software/docker-data/Qdrant-data` | `D:/java-software/docker-data/sentinel-data` |

---

## docker run 启动命令（不用 docker-compose）

### 一行版（直接复制执行）

```bash
# MySQL
docker run -d --name spring-ai-mysql --restart unless-stopped -p 3306:3306 -e MYSQL_ROOT_PASSWORD=root123 -e MYSQL_DATABASE=spring_ai_db -v D:/java-software/docker-data/mysql8.0-data:/var/lib/mysql -v ./sql/init.sql:/docker-entrypoint-initdb.d/init.sql mysql:8.0 --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci

# Redis
docker run -d --name spring-ai-redis --restart unless-stopped -p 6379:6379 -v D:/java-software/docker-data/redis-data:/data redis:7-alpine redis-server --appendonly yes --requirepass spring123

# Qdrant
docker run -d --name spring-ai-qdrant --restart unless-stopped -p 6333:6333 -p 6334:6334 -v D:/java-software/docker-data/Qdrant-data:/qdrant/storage -e QDRANT__SERVICE__GRPC_PORT=6334 -e QDRANT__SERVICE__ENABLE_API_KEY=true -e QDRANT__SERVICE__API_KEY=spring123 qdrant/qdrant:v1.9.0

# Sentinel Dashboard
docker run -d --name spring-ai-sentinel --restart unless-stopped -p 8858:8858 -v D:/java-software/docker-data/sentinel-data:/root/logs/csp -e SERVER_PORT=8858 -e SENTINEL_AUTH_USERNAME=sentinel -e SENTINEL_AUTH_PASSWORD=sentinel bladex/sentinel-dashboard:1.8.8
```

### 多行版（方便阅读参数）

```bash
# MySQL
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

# Redis
docker run -d \
  --name spring-ai-redis \
  --restart unless-stopped \
  -p 6379:6379 \
  -v D:/java-software/docker-data/redis-data:/data \
  redis:7-alpine \
  redis-server --appendonly yes --requirepass spring123

# Qdrant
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

# Sentinel Dashboard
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


docker run -d \
  --name nacos \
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
  
  
  # 如果已有旧容器，先停止并删除
docker stop zipkin 2>nul & docker rm zipkin 2>nul

docker run -d \
  --name zipkin \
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
---

## application.yml 对应配置

容器启动后，Spring Boot 项目中 `application.yml` 需如下配置：

```yaml
spring:
  # MySQL — 对应 mysql 容器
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

  # Redis — 对应 redis 容器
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

  # Qdrant — 对应 qdrant 容器
  ai:
    vectorstore:
      qdrant:
        host: localhost
        port: 6334          # gRPC 端口，不是 HTTP 6333
        use-tls: false
        initialize-schema: true
        api-key: spring123

  # Sentinel — 对应 sentinel 容器
  cloud:
    sentinel:
      transport:
        dashboard: localhost:8858
        port: 8719
      eager: true
```

**各参数说明：**

| 配置项 | 值 | 对应容器参数 | 说明 |
|---|---|---|---|
| `datasource.url` | `jdbc:mysql://localhost:3306/spring_ai_db?...` | `-p 3306:3306`、`MYSQL_DATABASE=spring_ai_db` | JDBC 连接串，参数含义见下方 |
| `datasource.username` | `root` | MySQL 默认用户 | 无需在容器启动时显式指定 |
| `datasource.password` | `root123` | `MYSQL_ROOT_PASSWORD=root123` | root 用户密码 |
| `data.redis.host` | `localhost` | 本地 | Redis 地址 |
| `data.redis.port` | `6379` | `-p 6379:6379` | Redis 端口 |
| `data.redis.password` | `spring123` | `--requirepass spring123` | Redis 密码 |
| `vectorstore.qdrant.host` | `localhost` | 本地 | Qdrant 地址 |
| `vectorstore.qdrant.port` | `6334` | `-p 6334:6334` | **gRPC 端口，注意不是 HTTP 6333** |
| `vectorstore.qdrant.use-tls` | `false` | 本地开发 | 不使用 TLS |
| `vectorstore.qdrant.initialize-schema` | `true` | — | 自动创建 Collection |
| `vectorstore.qdrant.api-key` | `spring123` | `QDRANT__SERVICE__API_KEY=spring123` | Qdrant API Key |
| `sentinel.transport.dashboard` | `localhost:8858` | `-p 8858:8858` | Sentinel Dashboard 地址 |
| `sentinel.transport.port` | `8719` | — | Sentinel 客户端通信端口 |
| `sentinel.eager` | `true` | — | 启动时立即注册到 Dashboard |

**MySQL JDBC URL 参数：**

| 参数 | 说明 |
|---|---|
| `useUnicode=true` | 启用 Unicode 编码 |
| `characterEncoding=utf-8` | 字符编码 UTF-8 |
| `serverTimezone=Asia/Shanghai` | 时区设为东八区 |
| `useSSL=false` | 关闭 SSL（本地开发） |
| `allowPublicKeyRetrieval=true` | MySQL 8.0+ 允许获取公钥 |

---

## 常用命令

### 容器管理

```bash
# 启动
docker-compose up -d

# 查看状态
docker-compose ps

# 查看日志
docker-compose logs -f

# 停止
docker-compose down

# 停止并删除数据（⚠️ 数据丢失）
docker-compose down -v
```

### 容器连接

```bash
# MySQL — 进入 mysql 命令行
docker exec -it spring-ai-mysql mysql -uroot -proot123

# Redis — 进入 redis-cli（带密码）
docker exec -it spring-ai-redis redis-cli -a spring123

# Redis — 先连接再认证（推荐，避免密码暴露到 shell 历史）
docker exec -it spring-ai-redis redis-cli
> AUTH spring123
```

---

## 验证

```bash
# MySQL
docker exec spring-ai-mysql mysqladmin ping -h localhost

# Redis
docker exec spring-ai-redis redis-cli -a spring123 ping

# Qdrant
curl http://localhost:6333/health

# Qdrant Dashboard
http://localhost:6333/dashboard

# Sentinel Dashboard（用户名: sentinel，密码: sentinel）
http://localhost:8858
```
