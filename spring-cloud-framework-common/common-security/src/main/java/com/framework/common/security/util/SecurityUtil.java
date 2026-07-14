package com.framework.common.security.util;

import com.framework.common.core.constant.Constants;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 安全工具类，从请求头中读取当前登录用户信息。
 *
 * @author framework
 */
@Slf4j
public final class SecurityUtil {

    private SecurityUtil() {
    }

    /**
     * 获取当前登录用户 ID。
     */
    public static Long getCurrentUserId() {
        HttpServletRequest request = getCurrentRequest();
        if (request == null) {
            return null;
        }
        String userIdStr = request.getHeader(Constants.HEADER_USER_ID);
        return userIdStr != null ? Long.valueOf(userIdStr) : null;
    }

    /**
     * 获取当前登录用户名。
     */
    public static String getCurrentUsername() {
        HttpServletRequest request = getCurrentRequest();
        if (request == null) {
            return null;
        }
        return request.getHeader(Constants.HEADER_USERNAME);
    }

    /**
     * 获取当前请求对象。
     */
    private static HttpServletRequest getCurrentRequest() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return null;
        }
        return attributes.getRequest();
    }
}
