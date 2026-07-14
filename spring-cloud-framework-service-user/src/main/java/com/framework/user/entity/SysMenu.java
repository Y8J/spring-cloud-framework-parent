package com.framework.user.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.framework.common.core.base.BaseEntity;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 系统菜单/权限实体。
 *
 * @author framework
 */
@Getter
@Setter
@TableName("sys_menu")
public class SysMenu extends BaseEntity {

    /** 父菜单 ID，0 为根节点 */
    private Long parentId;

    /** 菜单名称 */
    private String menuName;

    /** 菜单类型：0-目录，1-菜单，2-按钮 */
    private Integer menuType;

    /** 路由路径 */
    private String path;

    /** 组件路径 */
    private String component;

    /** 权限标识 */
    private String perms;

    /** 菜单图标 */
    private String icon;

    /** 排序 */
    private Integer sort;

    /** 状态：0-隐藏，1-显示 */
    private Integer visible;

    /** 备注 */
    @TableField("remark")
    private String remark;

    /** 子菜单列表（非数据库字段，用于树形展示） */
    @TableField(exist = false)
    private List<SysMenu> children;
}
