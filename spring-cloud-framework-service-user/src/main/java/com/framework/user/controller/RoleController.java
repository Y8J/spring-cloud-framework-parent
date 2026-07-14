package com.framework.user.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.framework.common.core.result.Result;
import com.framework.common.security.annotation.PreAuthorizePerm;
import com.framework.user.entity.SysRole;
import com.framework.user.service.SysRoleService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 角色管理控制器，提供角色 CRUD 和菜单权限分配功能。
 *
 * @author framework
 */
@RestController
@RequestMapping("/role")
public class RoleController {

    private final SysRoleService sysRoleService;

    public RoleController(SysRoleService sysRoleService) {
        this.sysRoleService = sysRoleService;
    }

    /**
     * 分页查询角色列表。
     */
    @GetMapping("/page")
    @PreAuthorizePerm("sys:role:list")
    public Result<Page<SysRole>> pageRoles(
            @RequestParam(name = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(name = "pageSize", defaultValue = "10") int pageSize,
            @RequestParam(name = "roleName", required = false) String roleName) {
        return Result.success(sysRoleService.pageRoles(pageNum, pageSize, roleName));
    }

    /**
     * 查询所有角色（不分页，用于下拉选择）。
     */
    @GetMapping("/list")
    @PreAuthorizePerm("sys:role:list")
    public Result<List<SysRole>> listRoles() {
        return Result.success(sysRoleService.listAll());
    }

    /**
     * 新增角色，可选同时分配菜单权限。
     */
    @PostMapping
    @PreAuthorizePerm("sys:role:add")
    public Result<Void> addRole(@RequestBody SysRole role,
                                 @RequestParam(name = "menuIds", required = false) List<Long> menuIds) {
        sysRoleService.addRole(role, menuIds);
        return Result.success();
    }

    /**
     * 更新角色，可选同时更新菜单权限。
     */
    @PutMapping("/{id}")
    @PreAuthorizePerm("sys:role:edit")
    public Result<Void> updateRole(@PathVariable(name = "id") Long id,
                                    @RequestBody SysRole role,
                                    @RequestParam(name = "menuIds", required = false) List<Long> menuIds) {
        role.setId(id);
        sysRoleService.updateRole(role, menuIds);
        return Result.success();
    }

    /**
     * 删除角色。
     */
    @DeleteMapping("/{id}")
    @PreAuthorizePerm("sys:role:delete")
    public Result<Void> deleteRole(@PathVariable(name = "id") Long id) {
        sysRoleService.removeById(id);
        return Result.success();
    }

    /**
     * 查询角色已分配的菜单 ID 列表。
     */
    @GetMapping("/{id}/menus")
    @PreAuthorizePerm("sys:role:list")
    public Result<List<Long>> getRoleMenuIds(@PathVariable(name = "id") Long id) {
        return Result.success(sysRoleService.getMenuIdsByRoleId(id));
    }

    /**
     * 保存角色的菜单权限分配。
     */
    @PutMapping("/{id}/menus")
    @PreAuthorizePerm("sys:role:edit")
    public Result<Void> assignRoleMenus(@PathVariable(name = "id") Long id, @RequestBody Map<String, List<Long>> body) {
        List<Long> menuIds = body.get("menuIds");
        sysRoleService.assignRoleMenus(id, menuIds);
        return Result.success();
    }

    /**
     * 查询用户拥有的角色列表。
     */
    @GetMapping("/user/{userId}")
    @PreAuthorizePerm("sys:role:list")
    public Result<List<SysRole>> getRolesByUserId(@PathVariable(name = "userId") Long userId) {
        return Result.success(sysRoleService.getRolesByUserId(userId));
    }
}
