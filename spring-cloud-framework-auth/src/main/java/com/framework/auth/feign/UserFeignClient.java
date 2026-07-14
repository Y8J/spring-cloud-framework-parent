package com.framework.auth.feign;

import com.framework.common.core.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

/**
 * 用户服务 Feign 客户端，用于获取用户详细信息。
 *
 * @author framework
 */
@FeignClient(name = "spring-cloud-framework-service-user", path = "/user")
public interface UserFeignClient {

    /**
     * 根据用户名查询用户信息（含加密密码、角色列表）。
     *
     * @param username 用户名
     * @return 用户信息 Map（包含 id、username、password、roles 等）
     */
    @GetMapping("/internal/getByUsername")
    Result<Map<String, Object>> getByUsername(@RequestParam("username") String username);
}
