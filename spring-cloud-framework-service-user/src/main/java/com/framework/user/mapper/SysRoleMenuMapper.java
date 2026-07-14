package com.framework.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.framework.user.entity.SysRoleMenu;
import org.apache.ibatis.annotations.Mapper;

/**
 * 角色-菜单关联 Mapper。
 *
 * @author framework
 */
@Mapper
public interface SysRoleMenuMapper extends BaseMapper<SysRoleMenu> {
}
