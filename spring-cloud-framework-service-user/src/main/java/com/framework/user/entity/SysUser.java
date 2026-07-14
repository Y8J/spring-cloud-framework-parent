package com.framework.user.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.framework.common.core.base.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 系统用户实体。
 *
 * @author framework
 */
@Getter
@Setter
@TableName("sys_user")
public class SysUser extends BaseEntity {

    /** 用户名 */
    private String username;

    /** 密码（BCrypt 加密存储） */
    private String password;

    /** 昵称 */
    private String nickname;

    /** 邮箱 */
    private String email;

    /** 手机号 */
    private String phone;

    /** 头像 URL */
    private String avatar;

    /** 状态：0-禁用，1-正常 */
    private Integer status;

    /** 备注 */
    @TableField("remark")
    private String remark;
}
