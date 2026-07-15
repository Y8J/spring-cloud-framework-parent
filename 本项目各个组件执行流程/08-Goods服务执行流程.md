# Goods 服务执行流程详解

> 端口：8084 | 数据库：framework_goods | Redis 缓存

---

## 一、角色定位

Goods 服务是系统的**商品管理服务**，集成 Redis 缓存提升查询性能。

| 职责 | 说明 |
|------|------|
| **商品 CRUD** | 商品的增删改查 |
| **Redis 缓存** | `@Cacheable` / `@CacheEvict` 注解自动管理缓存 |
| **Feign 接口** | 为 Order 服务提供商品查询 |

---

## 二、缓存架构

```
┌──────────────┐      ┌──────────────┐      ┌──────────┐
│  GoodsService │ ←→  │    Redis     │ ←→  │  MySQL   │
│  @Cacheable   │      │  goods:id:N  │      │  goods   │
│  @CacheEvict  │      │  缓存 30 分钟 │      │  持久化  │
└──────────────┘      └──────────────┘      └──────────┘
```

### 2.1 缓存策略

| 操作 | 缓存行为 | 说明 |
|------|---------|------|
| 查询单个 | `@Cacheable("goods")` | 缓存未命中查 MySQL，结果写入 Redis |
| 查询列表 | `@Cacheable("goodsList")` | 按查询条件缓存 |
| 新增 | `@CacheEvict("goodsList", allEntries=true)` | 清空列表缓存 |
| 修改 | `@CacheEvict(value="goods", key="#id")` | 清除单条缓存 + 清空列表缓存 |
| 删除 | `@CacheEvict(value="goods", key="#id")` | 同上 |

### 2.2 缓存配置

```java
// CacheConfig.java
@Configuration
@EnableCaching
public class CacheConfig {
    
    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory factory) {
        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofMinutes(30))           // 默认 30 分钟
            .serializeKeysWith(RedisSerializationContext
                .SerializationPair.fromSerializer(new StringRedisSerializer()))
            .serializeValuesWith(RedisSerializationContext
                .SerializationPair.fromSerializer(new GenericJackson2JsonRedisSerializer()))
            .disableCachingNullValues();                 // 不缓存 null
        return RedisCacheManager.builder(factory)
            .cacheDefaults(config)
            .build();
    }
}
```

---

## 三、查询流程

```mermaid
sequenceDiagram
    participant Client as 调用方
    participant Ctl as GoodsController
    participant Svc as GoodsService
    participant Redis as Redis
    participant DB as MySQL

    Client->>Ctl: GET /goods/{id}
    Ctl->>Svc: getGoodsById(id)
    Svc->>Redis: GET goods::1
    alt 缓存命中
        Redis-->>Svc: 商品 JSON
        Svc-->>Client: 商品数据
    else 缓存未命中
        Svc->>DB: SELECT * FROM goods WHERE id = ?
        DB-->>Svc: 商品数据
        Svc->>Redis: SET goods::1, 商品 JSON, EX 1800
        Svc-->>Client: 商品数据
    end
```

---

## 四、Controller 接口

| 接口 | 方法 | 说明 | 缓存 |
|------|------|------|------|
| `/goods/page` | GET | 分页列表 | `goodsList` |
| `/goods/{id}` | GET | 商品详情 | `goods::{id}` |
| `/goods` | POST | 新增商品 | 清空列表缓存 |
| `/goods` | PUT | 修改商品 | 清除单条+列表缓存 |
| `/goods/{id}` | DELETE | 删除商品 | 清除单条+列表缓存 |
| `/goods/internal/getGoodsById` | GET | 内部查询（Feign） | 走缓存 |

---

## 五、数据模型

```sql
CREATE TABLE goods (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    name        VARCHAR(200)  NOT NULL COMMENT '商品名称',
    description TEXT          COMMENT '商品描述',
    price       DECIMAL(10,2) NOT NULL COMMENT '价格',
    stock       INT           NOT NULL DEFAULT 0 COMMENT '库存',
    status      TINYINT       NOT NULL DEFAULT 1 COMMENT '状态：1上架 0下架',
    create_time DATETIME      NOT NULL,
    update_time DATETIME      NOT NULL
);
```

---

## 六、关键注意事项

1. **缓存一致性**：修改/删除时必须清除相关缓存，避免脏数据
2. **缓存穿透**：`disableCachingNullValues()` 防止缓存 null 值
3. **序列化**：使用 `GenericJackson2JsonRedisSerializer`，需确保实体类可序列化
4. **缓存雪崩**：不同 key 设置随机过期时间偏移，避免同时过期
5. **库存扣减**：高并发下需考虑 Redis 分布式锁或 Lua 脚本原子操作
