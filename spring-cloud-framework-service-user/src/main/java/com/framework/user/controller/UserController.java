package com.framework.user.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.framework.common.core.result.Result;
import com.framework.common.security.annotation.PreAuthorizePerm;
import com.framework.common.security.util.SecurityUtil;
import com.framework.user.config.UserRelated2Config;
import com.framework.user.config.UserRelated3Config;
import com.framework.user.config.UserRelatedConfig;
import com.framework.user.entity.SysUser;
import com.framework.user.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户管理控制器，提供用户 CRUD、状态切换、角色分配等功能。
 *
 * @author framework
 */
@Slf4j
@RestController
@RequestMapping("/user")
public class UserController {

    private final SysUserService sysUserService;

    private final UserRelatedConfig userRelatedConfig;

    private final UserRelated2Config userRelated2Config;

    private final UserRelated3Config userRelated3Config;

    public UserController(SysUserService sysUserService,
                          UserRelatedConfig userRelatedConfig,
                          UserRelated2Config userRelated2Config,
                          UserRelated3Config userRelated3Config) {
        this.sysUserService = sysUserService;
        this.userRelatedConfig = userRelatedConfig;
        this.userRelated2Config = userRelated2Config;
        this.userRelated3Config = userRelated3Config;
    }

    /**
     * 获取当前登录用户信息。
     */
    @GetMapping("/info")
    public Result<Map<String, Object>> getUserInfo() {
        Long userId = SecurityUtil.getCurrentUserId();
        SysUser user = sysUserService.getById(userId);
        if (user == null) {
            return Result.fail("用户不存在");
        }
        List<String> roles = sysUserService.getRoleCodesByUserId(userId);
        List<String> perms = sysUserService.getPermsByUserId(userId);

        Map<String, Object> info = new HashMap<>();
        info.put("id", user.getId());
        info.put("username", user.getUsername());
        info.put("nickname", user.getNickname());
        info.put("email", user.getEmail());
        info.put("phone", user.getPhone());
        info.put("avatar", user.getAvatar());
        info.put("roles", roles);
        info.put("perms", perms);
        return Result.success(info);
    }

    /**
     * 分页查询用户列表，支持按用户名、手机号、状态筛选。
     */
    @GetMapping("/page")
    @PreAuthorizePerm("sys:user:list")
    public Result<Page<SysUser>> pageUsers(
            @RequestParam(name = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(name = "pageSize", defaultValue = "10") int pageSize,
            @RequestParam(name = "username", required = false) String username,
            @RequestParam(name = "phone", required = false) String phone,
            @RequestParam(name = "status", required = false) Integer status) {
        return Result.success(sysUserService.pageUsers(pageNum, pageSize, username, phone, status));
    }

    /**
     * 新增用户，可选同时分配角色。
     */
    @PostMapping
    @PreAuthorizePerm("sys:user:add")
    public Result<Void> addUser(@RequestBody SysUser user,
                                 @RequestParam(name = "roleIds", required = false) List<Long> roleIds) {
        sysUserService.addUser(user, roleIds);
        return Result.success();
    }

    /**
     * 更新用户信息，可选同时更新角色分配。
     */
    @PutMapping("/{id}")
    @PreAuthorizePerm("sys:user:edit")
    public Result<Void> updateUser(@PathVariable(name = "id") Long id,
                                    @RequestBody SysUser user,
                                    @RequestParam(name = "roleIds", required = false) List<Long> roleIds) {
        user.setId(id);
        sysUserService.updateUser(user, roleIds);
        return Result.success();
    }

    /**
     * 分配用户角色。
     */
    @PutMapping("/{id}/roles")
    @PreAuthorizePerm("sys:user:edit")
    public Result<Void> assignRoles(@PathVariable(name = "id") Long id,
                                     @RequestBody List<Long> roleIds) {
        sysUserService.updateUserRoles(id, roleIds);
        return Result.success();
    }

    /**
     * 删除用户（逻辑删除）。
     */
    @DeleteMapping("/{id}")
    @PreAuthorizePerm("sys:user:delete")
    public Result<Void> deleteUser(@PathVariable(name = "id") Long id) {
        sysUserService.removeById(id);
        return Result.success();
    }

    /**
     * 切换用户启用/禁用状态。
     */
    @PutMapping("/{id}/status")
    @PreAuthorizePerm("sys:user:edit")
    public Result<Void> toggleUserStatus(@PathVariable(name = "id") Long id, @RequestBody Map<String, Integer> body) {
        Integer status = body.get("status");
        if (status == null || (status != 0 && status != 1)) {
            return Result.fail("状态值无效，必须为 0 或 1");
        }
        sysUserService.updateStatus(id, status);
        return Result.success();
    }

    /**
     * 重置用户密码。
     */
    @PutMapping("/{id}/resetPwd")
    @PreAuthorizePerm("sys:user:edit")
    public Result<Void> resetPassword(@PathVariable(name = "id") Long id, @RequestBody Map<String, String> body) {
        String password = body.get("password");
        if (password == null || password.length() < 6) {
            return Result.fail("密码至少6位");
        }
        sysUserService.resetPassword(id, password);
        return Result.success();
    }

    /**
     * 内部接口：根据用户名查询用户信息（含密码），供 auth-service 调用。
     */
    @GetMapping("/internal/getByUsername")
    public Result<Map<String, Object>> internalGetByUsername(@RequestParam(name = "username") String username) {
        // 打印 Nacos 动态配置，验证 @RefreshScope 是否生效
        logUserRelatedConfig(username);

        SysUser user = sysUserService.getByUsername(username);
        if (user == null) {
            return Result.fail("用户不存在");
        }
        List<String> roles = sysUserService.getRoleCodesByUserId(user.getId());

        Map<String, Object> data = new HashMap<>();
        data.put("id", user.getId());
        data.put("username", user.getUsername());
        data.put("password", user.getPassword());
        data.put("nickname", user.getNickname());
        data.put("status", user.getStatus());
        data.put("roles", roles);
        return Result.success(data);
    }

    /**
     * 打印 user-related 动态配置日志。
     *
     * @param username 请求的用户名
     */
    private void logUserRelatedConfig(String username) {
        // ==================== user-related 配置 ====================
        if (!userRelatedConfig.isEnableInternalLog()) {
            log.debug("[user-related] 内部日志已关闭, username={}", username);
        } else {
            log.info("[user-related] internal/getByUsername 被调用, username={}", username);
            log.info("[user-related] enableInternalLog={}, logLevel={}, greeting={}",
                    userRelatedConfig.isEnableInternalLog(),
                    userRelatedConfig.getLogLevel(),
                    userRelatedConfig.getGreeting());
            if ("detail".equalsIgnoreCase(userRelatedConfig.getLogLevel())) {
                log.info("[user-related] 详细模式: 当前配置类 hashCode={}, 确认 @RefreshScope 代理生效",
                        userRelatedConfig.hashCode());
            }
        }

        // ==================== user-related2 配置 ====================
        logUserRelated2Config(username);

        // ==================== user-related3 配置 ====================
        logUserRelated3Config(username);
    }

    /**
     * 打印 user-related2 动态配置日志。
     *
     * @param username 请求的用户名
     */
    private void logUserRelated2Config(String username) {
        if (!userRelated2Config.isYjLog()) {
            log.debug("[user-related2] 日志已关闭, username={}", username);
            return;
        }
        log.info("[user-related2] yjLog={}, yjLevel={}, greeting={}",
                userRelated2Config.isYjLog(),
                userRelated2Config.getYjLevel(),
                userRelated2Config.getGreeting());
        if ("detail".equalsIgnoreCase(userRelated2Config.getYjLevel())) {
            log.info("[user-related2] 详细模式: 当前配置类 hashCode={}, 确认 @RefreshScope 代理生效",
                    userRelated2Config.hashCode());
        }
    }

    /**
     * 打印 user-related3 动态配置日志。
     *
     * @param username 请求的用户名
     */
    private void logUserRelated3Config(String username) {
        if (!userRelated3Config.isYhLog()) {
            log.debug("[user-related3] 日志已关闭, username={}", username);
            return;
        }
        log.info("[user-related3] yhLog={}, yhLevel={}, greeting={}",
                userRelated3Config.isYhLog(),
                userRelated3Config.getYhLevel(),
                userRelated3Config.getGreeting());
        if ("detail".equalsIgnoreCase(userRelated3Config.getYhLevel())) {
            log.info("[user-related3] 详细模式: 当前配置类 hashCode={}, 确认 @RefreshScope 代理生效",
                    userRelated3Config.hashCode());
        }
    }

    /**
     * 内部接口：根据用户 ID 查询用户基本信息，供其他服务调用。
     */
    @GetMapping("/internal/getById")
    public Result<Map<String, Object>> internalGetById(@RequestParam(name = "userId") Long userId) {
        SysUser user = sysUserService.getById(userId);
        if (user == null) {
            return Result.fail("用户不存在");
        }
        Map<String, Object> data = new HashMap<>();
        data.put("id", user.getId());
        data.put("username", user.getUsername());
        data.put("nickname", user.getNickname());
        return Result.success(data);
    }
}
