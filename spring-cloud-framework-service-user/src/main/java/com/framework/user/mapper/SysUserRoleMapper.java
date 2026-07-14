package com.framework.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.framework.user.entity.SysUserRole;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户-角色关联 Mapper。
 *
 * @author framework
 */
@Mapper
public interface SysUserRoleMapper extends BaseMapper<SysUserRole> {
}
