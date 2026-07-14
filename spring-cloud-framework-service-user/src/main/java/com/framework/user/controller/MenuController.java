package com.framework.user.controller;

import com.framework.common.core.result.Result;
import com.framework.common.security.annotation.PreAuthorizePerm;
import com.framework.common.security.util.SecurityUtil;
import com.framework.user.entity.SysMenu;
import com.framework.user.service.SysMenuService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 菜单管理控制器，提供菜单树查询和 CRUD 功能。
 *
 * @author framework
 */
@RestController
@RequestMapping("/menu")
public class MenuController {

    private final SysMenuService sysMenuService;

    public MenuController(SysMenuService sysMenuService) {
        this.sysMenuService = sysMenuService;
    }

    /**
     * 获取菜单树（管理端全部菜单）。
     */
    @GetMapping("/tree")
    @PreAuthorizePerm("sys:menu:list")
    public Result<List<SysMenu>> getMenuTree() {
        return Result.success(sysMenuService.getMenuTree());
    }

    /**
     * 获取当前用户的菜单树（前端路由渲染用）。
     */
    @GetMapping("/userTree")
    public Result<List<SysMenu>> getUserMenuTree() {
        Long userId = SecurityUtil.getCurrentUserId();
        return Result.success(sysMenuService.getMenuTreeByUserId(userId));
    }

    /**
     * 新增菜单。
     */
    @PostMapping
    @PreAuthorizePerm("sys:menu:add")
    public Result<Void> addMenu(@RequestBody SysMenu menu) {
        sysMenuService.save(menu);
        return Result.success();
    }

    /**
     * 更新菜单。
     */
    @PutMapping("/{id}")
    @PreAuthorizePerm("sys:menu:edit")
    public Result<Void> updateMenu(@PathVariable(name = "id") Long id, @RequestBody SysMenu menu) {
        menu.setId(id);
        sysMenuService.updateById(menu);
        return Result.success();
    }

    /**
     * 删除菜单（含子菜单）。
     */
    @DeleteMapping("/{id}")
    @PreAuthorizePerm("sys:menu:delete")
    public Result<Void> deleteMenu(@PathVariable(name = "id") Long id) {
        sysMenuService.removeById(id);
        return Result.success();
    }

    /**
     * 查询角色拥有的菜单 ID 列表。
     */
    @GetMapping("/role/{roleId}")
    @PreAuthorizePerm("sys:role:list")
    public Result<List<Long>> getMenuIdsByRoleId(@PathVariable(name = "roleId") Long roleId) {
        return Result.success(sysMenuService.getMenuIdsByRoleId(roleId));
    }
}
