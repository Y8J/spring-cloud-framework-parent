# Order 服务执行流程详解

> 端口：8085 | 数据库：framework_order | Redisson 分布式锁

---

## 一、角色定位

Order 服务是系统的**订单管理服务**，通过 Feign 调用 Goods 和 User 服务，使用 Redisson 实现分布式锁。

| 职责 | 说明 |
|------|------|
| **订单 CRUD** | 订单的创建、查询、状态流转 |
| **服务编排** | 创建订单时 Feign 调用 Goods 查商品、User 验用户 |
| **分布式锁** | Redisson 防止库存超卖、订单重复提交 |
| **事务管理** | 本地事务保证订单数据一致性 |

---

## 二、创建订单全流程

```mermaid
sequenceDiagram
    participant Client as 客户端
    participant OrderCtl as OrderController
    participant OrderSvc as OrderService
    participant Redisson as Redisson
    participant GoodsFeign as GoodsFeignClient
    participant UserFeign as UserFeignClient
    participant GoodsSvc as Goods Service
    participant UserSvc as User Service
    participant DB as MySQL(Order)

    Client->>OrderCtl: POST /order {goodsId, quantity}
    
    OrderCtl->>OrderSvc: createOrder(dto)
    OrderSvc->>Redisson: tryLock("order:create:{userId}")
    alt 获取锁失败
        Redisson-->>OrderSvc: false
        OrderSvc-->>Client: 操作频繁，请稍后重试
    else 获取锁成功
        OrderSvc->>GoodsFeign: getGoodsById(goodsId)
        GoodsFeign->>GoodsSvc: Feign 调用
        GoodsSvc-->>OrderSvc: 商品信息（名称、价格）
        
        OrderSvc->>UserFeign: getUserById(userId)
        UserFeign->>UserSvc: Feign 调用
        UserSvc-->>OrderSvc: 用户信息
        
        OrderSvc->>OrderSvc: 计算订单金额
        OrderSvc->>DB: INSERT INTO orders
        DB-->>OrderSvc: 订单创建成功
        
        OrderSvc->>Redisson: unlock()
        OrderSvc-->>Client: 订单详情
    end
```

---

## 三、分布式锁机制

### 3.1 Redisson 配置

```java
// Redisson 自动配置（Spring Boot Starter）
// application.yml
spring:
  redis:
    redisson:
      config: |
        singleServerConfig:
          address: "redis://127.0.0.1:6379"
          password: spring123
```

### 3.2 锁使用示例

```java
@Service
public class OrderService {
    
    public Order createOrder(OrderDTO dto) {
        String lockKey = "order:create:" + SecurityUtil.getCurrentUserId();
        RLock lock = redissonClient.getLock(lockKey);
        
        try {
            // 尝试获取锁，等待 5 秒，锁持有时间 10 秒
            if (!lock.tryLock(5, 10, TimeUnit.SECONDS)) {
                throw new BusinessException("操作频繁，请稍后重试");
            }
            
            // 1. 查询商品
            Result<Goods> goodsResult = goodsFeignClient.getGoodsById(dto.getGoodsId());
            
            // 2. 创建订单
            Order order = new Order();
            // ... 设置订单属性
            orderMapper.insert(order);
            
            return order;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("系统繁忙");
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
```

---

## 四、Controller 接口

| 接口 | 方法 | 说明 | 权限 |
|------|------|------|------|
| `/order/page` | GET | 订单分页列表 | `order:list` |
| `/order/{id}` | GET | 订单详情 | 登录即可 |
| `/order` | POST | 创建订单 | `order:create` |
| `/order/{id}/cancel` | PUT | 取消订单 | `order:cancel` |
| `/order/{id}` | DELETE | 删除订单 | `order:delete` |

---

## 五、服务调用关系

```
Order Service (8085)
    │
    ├── Feign → Goods Service (8084)
    │   └── getGoodsById(goodsId)
    │
    ├── Feign → User Service (8082)
    │   └── getUserById(userId)
    │
    └── Redisson → Redis
        └── 分布式锁: order:create:{userId}
```

---

## 六、数据模型

```sql
CREATE TABLE orders (
    id           BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_no     VARCHAR(32)   NOT NULL COMMENT '订单号',
    user_id      BIGINT        NOT NULL COMMENT '用户ID',
    goods_id     BIGINT        NOT NULL COMMENT '商品ID',
    goods_name   VARCHAR(200)  NOT NULL COMMENT '商品名称',
    goods_price  DECIMAL(10,2) NOT NULL COMMENT '商品单价',
    quantity     INT           NOT NULL COMMENT '数量',
    total_amount DECIMAL(10,2) NOT NULL COMMENT '总金额',
    status       TINYINT       NOT NULL DEFAULT 0 COMMENT '0待支付 1已支付 2已取消',
    create_time  DATETIME      NOT NULL,
    update_time  DATETIME      NOT NULL
);
```

---

## 七、关键注意事项

1. **分布式锁**：`finally` 块中确保锁释放，避免死锁
2. **Feign 超时**：创建订单涉及两次 Feign 调用，注意总耗时不超过 HTTP 超时
3. **事务边界**：本地事务仅保证订单表一致性，库存扣减等跨服务操作需考虑最终一致性
4. **订单号生成**：建议使用雪花算法或 Redis 自增，确保全局唯一
5. **锁粒度**：按 `userId` 加锁，不同用户并发不受影响
