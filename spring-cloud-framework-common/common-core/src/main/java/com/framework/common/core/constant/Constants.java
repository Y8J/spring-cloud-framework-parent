package com.framework.common.core.constant;

/**
 * 系统常量。
 *
 * @author framework
 */
public final class Constants {

    private Constants() {
    }

    /** 请求头：用户 ID */
    public static final String HEADER_USER_ID = "X-User-Id";

    /** 请求头：用户名 */
    public static final String HEADER_USERNAME = "X-Username";

    /** 请求头：Token */
    public static final String HEADER_AUTHORIZATION = "Authorization";

    /** Token 前缀 */
    public static final String TOKEN_PREFIX = "Bearer ";

    /** Redis Key 前缀：Token 黑名单 */
    public static final String REDIS_TOKEN_BLACKLIST_PREFIX = "token:blacklist:";

    /** Redis Key 前缀：登录失败次数 */
    public static final String REDIS_LOGIN_FAIL_PREFIX = "login:fail:";

    /** Redis Key 前缀：商品缓存 */
    public static final String REDIS_GOODS_CACHE_PREFIX = "goods:cache:";

    /** 登录失败锁定次数 */
    public static final int LOGIN_FAIL_MAX_COUNT = 5;

    /** 登录失败锁定时间（分钟） */
    public static final int LOGIN_FAIL_LOCK_MINUTES = 30;

    /** Access Token 过期时间（秒） */
    public static final long ACCESS_TOKEN_EXPIRE = 7200;

    /** Refresh Token 过期时间（秒） */
    public static final long REFRESH_TOKEN_EXPIRE = 604800;
}
