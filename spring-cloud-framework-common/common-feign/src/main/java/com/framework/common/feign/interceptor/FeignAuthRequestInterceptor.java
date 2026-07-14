package com.framework.common.feign.interceptor;

import com.framework.common.core.constant.Constants;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Feign 请求拦截器，自动将当前请求中的用户上下文（X-User-Id、X-Username）传递到下游服务。
 *
 * @author framework
 */
@Slf4j
public class FeignAuthRequestInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return;
        }

        HttpServletRequest request = attributes.getRequest();
        String userId = request.getHeader(Constants.HEADER_USER_ID);
        String username = request.getHeader(Constants.HEADER_USERNAME);

        if (userId != null) {
            template.header(Constants.HEADER_USER_ID, userId);
        }
        if (username != null) {
            template.header(Constants.HEADER_USERNAME, username);
        }
    }
}
