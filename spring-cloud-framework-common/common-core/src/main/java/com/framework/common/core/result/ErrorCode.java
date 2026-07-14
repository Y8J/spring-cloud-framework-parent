package com.framework.common.core.result;

import lombok.Getter;

/**
 * 统一错误码枚举。
 *
 * @author framework
 */
@Getter
public enum ErrorCode {

    /** 成功 */
    SUCCESS(200, "操作成功"),

    /** 客户端错误 */
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未授权，请先登录"),
    FORBIDDEN(403, "无权限访问"),
    NOT_FOUND(404, "资源不存在"),
    METHOD_NOT_ALLOWED(405, "请求方法不支持"),
    CONFLICT(409, "数据冲突"),

    /** 服务端错误 */
    INTERNAL_ERROR(500, "服务器内部错误"),
    SERVICE_UNAVAILABLE(503, "服务暂不可用"),

    /** 认证相关 */
    TOKEN_EXPIRED(1001, "Token 已过期"),
    TOKEN_INVALID(1002, "Token 无效"),
    TOKEN_BLACKLISTED(1003, "Token 已被加入黑名单"),
    LOGIN_FAILED(1004, "用户名或密码错误"),
    ACCOUNT_LOCKED(1005, "账号已被锁定，请稍后再试"),

    /** 用户相关 */
    USER_NOT_FOUND(2001, "用户不存在"),
    USERNAME_EXISTS(2002, "用户名已存在"),
    ROLE_NOT_FOUND(2003, "角色不存在"),
    MENU_NOT_FOUND(2004, "菜单不存在"),

    /** 商品相关 */
    GOODS_NOT_FOUND(3001, "商品不存在"),
    GOODS_STOCK_INSUFFICIENT(3002, "商品库存不足"),

    /** 订单相关 */
    ORDER_NOT_FOUND(4001, "订单不存在"),
    ORDER_STATUS_ERROR(4002, "订单状态异常"),

    /** AI 相关 */
    AI_SERVICE_ERROR(5001, "AI 服务调用失败"),
    PROMPT_TEMPLATE_NOT_FOUND(5002, "提示词模板不存在");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
