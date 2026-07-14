package com.framework.user.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.framework.common.core.base.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 系统角色实体。
 *
 * @author framework
 */
@Getter
@Setter
@TableName("sys_role")
public class SysRole extends BaseEntity {

    /** 角色编码 */
    private String roleCode;

    /** 角色名称 */
    private String roleName;

    /** 角色描述 */
    @TableField("remark")
    private String remark;

    /** 状态：0-禁用，1-正常 */
    private Integer status;

    /** 排序 */
    private Integer sort;
}
