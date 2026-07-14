package com.framework.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.framework.common.core.exception.BusinessException;
import com.framework.user.entity.SysRole;
import com.framework.user.entity.SysRoleMenu;
import com.framework.user.entity.SysUserRole;
import com.framework.user.mapper.SysRoleMapper;
import com.framework.user.mapper.SysRoleMenuMapper;
import com.framework.user.mapper.SysUserRoleMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 系统角色服务。
 *
 * @author framework
 */
@Slf4j
@Service
public class SysRoleService extends ServiceImpl<SysRoleMapper, SysRole> {

    private final SysRoleMenuMapper sysRoleMenuMapper;
    private final SysUserRoleMapper sysUserRoleMapper;

    public SysRoleService(SysRoleMenuMapper sysRoleMenuMapper,
                          SysUserRoleMapper sysUserRoleMapper) {
        this.sysRoleMenuMapper = sysRoleMenuMapper;
        this.sysUserRoleMapper = sysUserRoleMapper;
    }

    /**
     * 分页查询角色列表。
     */
    public Page<SysRole> pageRoles(int pageNum, int pageSize, String roleName) {
        Page<SysRole> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<>();
        if (roleName != null && !roleName.isEmpty()) {
            wrapper.like(SysRole::getRoleName, roleName);
        }
        wrapper.orderByAsc(SysRole::getSort);
        return this.page(page, wrapper);
    }

    /**
     * 查询所有角色列表。
     */
    public List<SysRole> listAll() {
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(SysRole::getSort);
        return this.list(wrapper);
    }

    /**
     * 新增角色并分配菜单权限。
     */
    @Transactional(rollbackFor = Exception.class)
    public void addRole(SysRole role, List<Long> menuIds) {
        // 校验角色编码唯一
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysRole::getRoleCode, role.getRoleCode());
        if (this.count(wrapper) > 0) {
            throw new BusinessException("角色编码已存在");
        }
        this.save(role);
        saveRoleMenus(role.getId(), menuIds);
        log.info("新增角色: {}", role.getRoleName());
    }

    /**
     * 更新角色并更新菜单权限。
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateRole(SysRole role, List<Long> menuIds) {
        this.updateById(role);
        // 先删后增菜单权限
        LambdaQueryWrapper<SysRoleMenu> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysRoleMenu::getRoleId, role.getId());
        sysRoleMenuMapper.delete(wrapper);
        saveRoleMenus(role.getId(), menuIds);
        log.info("更新角色: {}", role.getRoleName());
    }

    /**
     * 查询角色已分配的菜单 ID 列表。
     */
    public List<Long> getMenuIdsByRoleId(Long roleId) {
        LambdaQueryWrapper<SysRoleMenu> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysRoleMenu::getRoleId, roleId);
        return sysRoleMenuMapper.selectList(wrapper).stream()
                .map(SysRoleMenu::getMenuId)
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 为角色分配菜单权限（先删后增）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void assignRoleMenus(Long roleId, List<Long> menuIds) {
        LambdaQueryWrapper<SysRoleMenu> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysRoleMenu::getRoleId, roleId);
        sysRoleMenuMapper.delete(wrapper);
        saveRoleMenus(roleId, menuIds);
        log.info("分配角色菜单权限: roleId={}, menuIds={}", roleId, menuIds);
    }

    /**
     * 查询用户拥有的角色列表。
     */
    public List<SysRole> getRolesByUserId(Long userId) {
        return this.baseMapper.selectRolesByUserId(userId);
    }

    /**
     * 保存角色菜单关联。
     */
    private void saveRoleMenus(Long roleId, List<Long> menuIds) {
        if (menuIds != null) {
            menuIds.forEach(menuId -> {
                SysRoleMenu rm = new SysRoleMenu();
                rm.setRoleId(roleId);
                rm.setMenuId(menuId);
                sysRoleMenuMapper.insert(rm);
            });
        }
    }
}
