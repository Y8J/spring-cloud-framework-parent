# User 服务执行流程详解

> 端口：8082 | 数据库：framework_user | RBAC 权限模型核心服务

---

## 一、角色定位

User 服务是系统的**用户与权限管理核心**，管理用户、角色、菜单（权限）的完整 RBAC 数据模型。

| 职责 | 说明 |
|------|------|
| **用户管理** | 用户的增删改查、密码 BCrypt 加密存储 |
| **角色管理** | 角色 CRUD，角色与菜单关联 |
| **菜单管理** | 菜单/权限点 CRUD，perms 权限标识 |
| **内部接口** | 为 Auth 服务提供用户查询（Feign 调用） |

---

## 二、数据模型（五表）

```
┌──────────┐     ┌───────────────┐     ┌──────────┐
│ sys_user │────→│ sys_user_role │←────│ sys_role │
│  id      │ 1:N │  user_id      │ N:1 │  id      │
│  username│     │  role_id      │     │  name    │
│  password│     └───────────────┘     │  code    │
│  status  │                           └────┬─────┘
└──────────┘                                │ 1:N
                                     ┌──────┴──────┐
                                     │sys_role_menu│
                                     │  role_id    │
                                     │  menu_id    │
                                     └──────┬──────┘
                                            │ N:1
                                     ┌──────┴──────┐
                                     │  sys_menu   │
                                     │  id         │
                                     │  name       │
                                     │  perms      │  ← 权限标识
                                     │  type       │  (目录/菜单/按钮)
                                     └─────────────┘
```

---

## 三、Controller 接口

| 接口 | 方法 | 说明 | 权限 |
|------|------|------|------|
| `/user/list` | GET | 用户分页列表 | `user:list` |
| `/user/{id}` | GET | 用户详情 | 登录即可 |
| `/user` | POST | 新增用户 | `user:add` |
| `/user` | PUT | 修改用户 | `user:edit` |
| `/user/{id}` | DELETE | 删除用户 | `user:delete` |
| `/user/internal/getByUsername` | GET | 内部查询（Feign） | 内部接口 |
| `/role/list` | GET | 角色列表 | `role:list` |
| `/role/{id}` | GET | 角色详情 | 登录即可 |
| `/role` | POST | 新增角色 | `role:add` |
| `/role` | PUT | 修改角色 | `role:edit` |
| `/role/{id}` | DELETE | 删除角色 | `role:delete` |
| `/menu/tree` | GET | 菜单树 | 登录即可 |
| `/menu/list` | GET | 菜单列表 | `menu:list` |
| `/menu` | POST | 新增菜单 | `menu:add` |
| `/menu` | PUT | 修改菜单 | `menu:edit` |
| `/menu/{id}` | DELETE | 删除菜单 | `menu:delete` |

---

## 四、权限查询流程（登录时）

```mermaid
sequenceDiagram
    participant Auth as Auth Service
    participant UserCtl as UserController
    participant UserSvc as SysUserService
    participant DB as MySQL

    Auth->>UserCtl: Feign GET /user/internal/getByUsername?username=admin
    UserCtl->>UserSvc: getByUsername(username)
    UserSvc->>DB: SELECT * FROM sys_user WHERE username = ?
    DB-->>UserSvc: 用户基本信息
    
    UserSvc->>DB: 五表 JOIN 查询权限
    Note over UserSvc,DB: sys_user → sys_user_role → sys_role<br/>→ sys_role_menu → sys_menu
    DB-->>UserSvc: 权限标识列表 ["user:list","user:add",...]
    
    UserSvc-->>UserCtl: 用户信息 + 权限列表
    UserCtl-->>Auth: {id, username, password(BCrypt), perms:[...]}
```

---

## 五、用户创建流程

```mermaid
flowchart TD
    A[POST /user] --> B{@PreAuthorizePerm 校验}
    B -->|无权限| C[返回 403]
    B -->|有权限| D[参数校验]
    D --> E{用户名唯一?}
    E -->|已存在| F[返回 业务异常：用户名已存在]
    E -->|唯一| G[BCryptPasswordEncoder.encode]
    G --> H[INSERT INTO sys_user]
    H --> I[INSERT INTO sys_user_role（角色关联）]
    I --> J[返回成功]
```

---

## 六、关键代码

### 6.1 密码加密

```java
// SecurityConfig.java
@Configuration
public class SecurityConfig {
    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
```

### 6.2 MyBatis-Plus 配置

```java
// MybatisPlusConfig.java
@Configuration
@MapperScan("com.framework.user.mapper")
public class MybatisPlusConfig {
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }
}
```

### 6.3 实体基类

```java
// BaseEntity.java
@Data
public class BaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
```

---

## 七、数据源配置（Nacos）

```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/framework_user?...  # 独立数据库
    username: root
    password: root123
    driver-class-name: com.mysql.cj.jdbc.Driver
    type: com.alibaba.druid.pool.DruidDataSource
```

---

## 八、关键注意事项

1. **独立数据库**：User 服务使用 `framework_user` 数据库，与其他服务数据隔离
2. **密码存储**：使用 BCrypt 加密，禁止明文或简单 MD5
3. **权限标识**：`sys_menu.perms` 字段存储如 `user:list`、`goods:delete` 格式的权限标识
4. **内部接口**：`/internal/` 路径的接口仅供 Feign 调用，不应对公网暴露
5. **逻辑删除**：建议使用逻辑删除而非物理删除
