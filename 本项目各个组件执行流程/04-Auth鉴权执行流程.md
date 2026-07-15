# Auth 鉴权执行流程详解

> Auth 服务端口：8081 | 三层防护：Gateway → AOP → RBAC

---

## 一、角色定位

鉴权体系采用**三层防护架构**：

| 层级 | 组件 | 职责 |
|------|------|------|
| **第一层** | Gateway `AuthGlobalFilter` | JWT 有效性校验、Redis 黑名单检查 |
| **第二层** | `@PreAuthorizePerm` + AOP | 方法级权限校验（按钮级控制） |
| **第三层** | 数据库 RBAC 模型 | 五表关联查询用户权限标识 |

---

## 二、整体架构

```
客户端请求 → Gateway(AuthGlobalFilter) → @PreAuthorizePerm(AOP) → RBAC(DB)
                   │                           │
              JWT校验+黑名单              方法级权限校验
              X-User-Id注入               X-User-Perms校验
```

---

## 三、登录流程

```mermaid
sequenceDiagram
    participant Client as 客户端
    participant Auth as AuthController
    participant Redis as Redis
    participant UserFeign as UserFeignClient
    participant UserSvc as User Service

    Client->>Auth: POST /auth/login {username, password}
    Auth->>Redis: 检查 login:fail:{username}:count
    alt 失败次数 >= 5
        Auth-->>Client: 账号已锁定30分钟
    else 未锁定
        Auth->>UserFeign: getByUsername(username)
        UserFeign->>UserSvc: Feign 调用
        UserSvc-->>Auth: 用户数据（含 BCrypt 密文）
        alt 密码不匹配
            Auth->>Redis: INCR login:fail:{username}:count, TTL 30min
            Auth-->>Client: 用户名或密码错误
        else 密码匹配
            Auth->>Redis: DEL login:fail:{username}:count
            Auth->>Auth: 生成 Access Token + Refresh Token
            Auth-->>Client: {accessToken, refreshToken, expiresIn}
        end
    end
```

### 3.1 JWT Token 结构

| 字段 | Access Token | Refresh Token |
|------|-------------|---------------|
| 有效期 | 7200 秒（2小时） | 604800 秒（7天） |
| 内容 | userId, username, perms | userId, username |
| 用途 | 业务请求鉴权 | 刷新 Access Token |

### 3.2 登录安全机制

| 机制 | 实现 |
|------|------|
| 密码加密 | BCrypt（`BCryptPasswordEncoder`） |
| 登录锁定 | 5 次失败后锁定 30 分钟（Redis 计数器） |
| Token 刷新 | 旧 Refresh Token 加入黑名单防重放 |

---

## 四、Token 刷新流程

```mermaid
sequenceDiagram
    participant Client as 客户端
    participant Auth as AuthController
    participant Redis as Redis

    Client->>Auth: POST /auth/refresh {refreshToken}
    Auth->>Auth: 校验 Refresh Token 有效性
    alt Token 无效或过期
        Auth-->>Client: 401 请重新登录
    else Token 有效
        Auth->>Redis: 旧 Refresh Token 加入黑名单
        Auth->>Auth: 签发新 Access Token + Refresh Token
        Auth-->>Client: {accessToken, refreshToken}
    end
```

---

## 五、退出登录流程

```mermaid
sequenceDiagram
    participant Client as 客户端
    participant Auth as AuthController
    participant Redis as Redis

    Client->>Auth: POST /auth/logout
    Auth->>Auth: 提取 Access Token
    Auth->>Redis: SET token:blacklist:{token} = "1"
    Auth->>Redis: EXPIRE = Token 剩余有效期
    Auth-->>Client: 退出成功
```

> Access Token 加入 Redis 黑名单后，Gateway 的 `AuthGlobalFilter` 会在后续请求中拦截该 Token。

---

## 六、方法级权限校验（@PreAuthorizePerm）

### 6.1 AOP 切面流程

```mermaid
flowchart TD
    A[方法被 @PreAuthorizePerm 标注] --> B[PreAuthorizePermAspect 拦截]
    B --> C{请求头中有 X-User-Id?}
    C -->|否| D[抛出 401 未登录]
    C -->|是| E{注解 value 为空?}
    E -->|是：仅需登录| F[放行]
    E -->|否：需要特定权限| G{请求头 X-User-Perms 包含所需权限?}
    G -->|否| H[抛出 403 无权限]
    G -->|是| F
```

### 6.2 使用示例

```java
// 仅需登录
@PreAuthorizePerm
@GetMapping("/user/profile")
public Result<User> getProfile() { ... }

// 需要特定权限
@PreAuthorizePerm("goods:delete")
@DeleteMapping("/goods/{id}")
public Result<Void> deleteGoods(@PathVariable Long id) { ... }

// 需要多个权限之一
@PreAuthorizePerm({"order:create", "order:admin"})
@PostMapping("/order")
public Result<Order> createOrder(@RequestBody OrderDTO dto) { ... }
```

### 6.3 权限传递链路

```
用户登录 → UserService 查询五表 → 获得 perms 列表
    → AuthController 生成 JWT（含 perms）
    → Gateway 解析 JWT 注入 X-User-Perms
    → FeignAuthRequestInterceptor 透传 Header
    → @PreAuthorizePerm 切面校验
```

---

## 七、RBAC 数据模型

### 7.1 五表关系

```
sys_user (用户)
    │ 1:N
    ▼
sys_user_role (用户角色关联)
    │ N:1
    ▼
sys_role (角色)
    │ 1:N
    ▼
sys_role_menu (角色菜单关联)
    │ N:1
    ▼
sys_menu (菜单/权限) ← perms 字段存储权限标识
```

### 7.2 权限查询 SQL

```sql
SELECT DISTINCT m.perms
FROM sys_user u
JOIN sys_user_role ur ON u.id = ur.user_id
JOIN sys_role r ON ur.role_id = r.id
JOIN sys_role_menu rm ON r.id = rm.role_id
JOIN sys_menu m ON rm.menu_id = m.id
WHERE u.id = ? AND m.perms IS NOT NULL
```

---

## 八、服务间鉴权传递

```mermaid
sequenceDiagram
    participant OrderSvc as Order Service
    participant FeignInterceptor as FeignAuthRequestInterceptor
    participant GoodsSvc as Goods Service
    participant GoodsAOP as @PreAuthorizePerm

    OrderSvc->>FeignInterceptor: 调用 GoodsFeignClient
    FeignInterceptor->>FeignInterceptor: 从 RequestContext 获取 X-User-Id, X-Username
    FeignInterceptor->>GoodsSvc: Feign 请求（带透传 Header）
    GoodsSvc->>GoodsAOP: 方法被 @PreAuthorizePerm 标注
    GoodsAOP->>GoodsAOP: 从 Header 获取 X-User-Id, X-User-Perms
    GoodsAOP->>GoodsAOP: 校验权限
    GoodsAOP-->>OrderSvc: 通过 / 拒绝
```

---

## 九、关键注意事项

1. **无状态设计**：不存 Session，状态通过 JWT 承载，Redis 仅存黑名单
2. **密码安全**：使用 BCrypt 加密，禁止明文存储
3. **Token 黑名单**：退出登录和刷新 Token 时旧 Token 进入黑名单防重放
4. **Feign 透传**：`FeignAuthRequestInterceptor` 确保服务间调用不丢失用户上下文
5. **权限最小化**：接口默认需要登录，敏感操作需显式声明权限标识
6. **登录锁定**：通过 Redis 计数器 + TTL 实现，无需数据库记录
