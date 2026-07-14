package com.framework.common.security.aspect;

import com.framework.common.core.constant.Constants;
import com.framework.common.core.exception.BusinessException;
import com.framework.common.core.result.ErrorCode;
import com.framework.common.security.annotation.PreAuthorizePerm;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 权限校验 AOP 切面，拦截 @PreAuthorizePerm 注解的方法。
 *
 * @author framework
 */
@Slf4j
@Aspect
@Component
public class PreAuthorizePermAspect {

    /**
     * 在方法执行前校验权限。
     */
    @Before("@annotation(preAuthorizePerm)")
    public void checkPermission(PreAuthorizePerm preAuthorizePerm) {
        HttpServletRequest request = getCurrentRequest();
        if (request == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        String userId = request.getHeader(Constants.HEADER_USER_ID);
        if (userId == null || userId.isEmpty()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        String[] requiredPerms = preAuthorizePerm.value();
        if (requiredPerms.length == 0) {
            // 未指定具体权限，仅校验登录状态，已通过
            return;
        }

        // 获取当前用户权限列表（从请求头或 Redis 中获取）
        String permHeader = request.getHeader("X-User-Perms");
        if (permHeader == null || permHeader.isEmpty()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        for (String required : requiredPerms) {
            if (permHeader.contains(required)) {
                return;
            }
        }

        throw new BusinessException(ErrorCode.FORBIDDEN);
    }

    private HttpServletRequest getCurrentRequest() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attributes != null ? attributes.getRequest() : null;
    }
}
