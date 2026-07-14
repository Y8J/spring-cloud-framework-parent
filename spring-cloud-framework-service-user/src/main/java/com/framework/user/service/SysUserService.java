package com.framework.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.framework.common.core.exception.BusinessException;
import com.framework.user.entity.SysUser;
import com.framework.user.entity.SysUserRole;
import com.framework.user.mapper.SysUserMapper;
import com.framework.user.mapper.SysUserRoleMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 系统用户服务。
 *
 * @author framework
 */
@Slf4j
@Service
public class SysUserService extends ServiceImpl<SysUserMapper, SysUser> {

    private final SysUserRoleMapper sysUserRoleMapper;
    private final BCryptPasswordEncoder passwordEncoder;

    public SysUserService(SysUserRoleMapper sysUserRoleMapper,
                          BCryptPasswordEncoder passwordEncoder) {
        this.sysUserRoleMapper = sysUserRoleMapper;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 根据用户名查询用户信息（含密码，仅供 auth-service 内部调用）。
     */
    public SysUser getByUsername(String username) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUser::getUsername, username);
        return this.getOne(wrapper);
    }

    /**
     * 分页查询用户列表，支持按用户名、手机号、状态筛选。
     */
    public Page<SysUser> pageUsers(int pageNum, int pageSize, String username, String phone, Integer status) {
        Page<SysUser> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        if (username != null && !username.isEmpty()) {
            wrapper.like(SysUser::getUsername, username);
        }
        if (phone != null && !phone.isEmpty()) {
            wrapper.like(SysUser::getPhone, phone);
        }
        if (status != null) {
            wrapper.eq(SysUser::getStatus, status);
        }
        wrapper.orderByDesc(SysUser::getCreateTime);
        return this.page(page, wrapper);
    }

    /**
     * 新增用户，密码 BCrypt 加密。
     */
    @Transactional(rollbackFor = Exception.class)
    public void addUser(SysUser user, List<Long> roleIds) {
        // 校验用户名唯一
        if (getByUsername(user.getUsername()) != null) {
            throw new BusinessException("用户名已存在");
        }
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        this.save(user);
        // 保存用户角色关联
        if (roleIds != null) {
            roleIds.forEach(roleId -> {
                SysUserRole ur = new SysUserRole();
                ur.setUserId(user.getId());
                ur.setRoleId(roleId);
                sysUserRoleMapper.insert(ur);
            });
        }
        log.info("新增用户: {}", user.getUsername());
    }

    /**
     * 更新用户信息。
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateUser(SysUser user, List<Long> roleIds) {
        // 密码不为空时才更新
        if (user.getPassword() != null && !user.getPassword().isEmpty()) {
            user.setPassword(passwordEncoder.encode(user.getPassword()));
        } else {
            user.setPassword(null);
        }
        this.updateById(user);
        // 更新用户角色关联：先删后增
        LambdaQueryWrapper<SysUserRole> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUserRole::getUserId, user.getId());
        sysUserRoleMapper.delete(wrapper);
        if (roleIds != null) {
            roleIds.forEach(roleId -> {
                SysUserRole ur = new SysUserRole();
                ur.setUserId(user.getId());
                ur.setRoleId(roleId);
                sysUserRoleMapper.insert(ur);
            });
        }
        log.info("更新用户: {}", user.getUsername());
    }

    /**
     * 更新用户启用/禁用状态。
     */
    public void updateStatus(Long id, int status) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setStatus(status);
        this.updateById(user);
        log.info("更新用户状态: id={}, status={}", id, status);
    }

    /**
     * 更新用户角色关联（先删后增）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateUserRoles(Long userId, List<Long> roleIds) {
        LambdaQueryWrapper<SysUserRole> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUserRole::getUserId, userId);
        sysUserRoleMapper.delete(wrapper);
        if (roleIds != null && !roleIds.isEmpty()) {
            roleIds.forEach(roleId -> {
                SysUserRole ur = new SysUserRole();
                ur.setUserId(userId);
                ur.setRoleId(roleId);
                sysUserRoleMapper.insert(ur);
            });
        }
        log.info("更新用户角色: userId={}, roleIds={}", userId, roleIds);
    }

    /**
     * 重置用户密码（BCrypt 加密）。
     */
    public void resetPassword(Long id, String password) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setPassword(passwordEncoder.encode(password));
        this.updateById(user);
        log.info("重置用户密码: id={}", id);
    }

    /**
     * 查询用户的角色编码列表。
     */
    public List<String> getRoleCodesByUserId(Long userId) {
        return this.baseMapper.selectRoleCodesByUserId(userId);
    }

    /**
     * 查询用户的权限标识列表。
     */
    public List<String> getPermsByUserId(Long userId) {
        return this.baseMapper.selectPermsByUserId(userId);
    }
}
