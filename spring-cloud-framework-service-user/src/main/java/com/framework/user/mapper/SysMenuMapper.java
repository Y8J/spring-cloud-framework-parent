package com.framework.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.framework.user.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 系统菜单 Mapper。
 *
 * @author framework
 */
@Mapper
public interface SysMenuMapper extends BaseMapper<SysMenu> {

    /**
     * 查询用户拥有的菜单列表。
     */
    @Select("SELECT DISTINCT m.* FROM sys_menu m "
            + "INNER JOIN sys_role_menu rm ON m.id = rm.menu_id "
            + "INNER JOIN sys_user_role ur ON rm.role_id = ur.role_id "
            + "WHERE ur.user_id = #{userId} AND m.visible = 1 "
            + "ORDER BY m.sort ASC")
    List<SysMenu> selectMenusByUserId(@Param("userId") Long userId);

    /**
     * 查询角色拥有的菜单 ID 列表。
     */
    @Select("SELECT menu_id FROM sys_role_menu WHERE role_id = #{roleId}")
    List<Long> selectMenuIdsByRoleId(@Param("roleId") Long roleId);
}
