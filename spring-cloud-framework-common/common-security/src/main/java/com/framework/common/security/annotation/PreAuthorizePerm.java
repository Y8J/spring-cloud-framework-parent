package com.framework.common.security.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 权限校验注解，标记在 Controller 方法上，配合 AOP 切面实现权限控制。
 * 不指定 value 时仅校验登录状态，指定 value 时校验是否拥有对应权限标识。
 *
 * @author framework
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface PreAuthorizePerm {

    /**
     * 所需的权限标识，如 "user:add"、"role:delete"。
     * 为空时仅校验登录状态。
     */
    String[] value() default {};
}
