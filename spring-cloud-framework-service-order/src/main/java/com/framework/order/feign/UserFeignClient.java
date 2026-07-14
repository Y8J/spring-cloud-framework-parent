package com.framework.order.feign;

import com.framework.common.core.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

/**
 * 用户服务 Feign 客户端。
 *
 * @author framework
 */
@FeignClient(name = "spring-cloud-framework-service-user", path = "/user")
public interface UserFeignClient {

    /**
     * 查询用户基本信息。
     */
    @GetMapping("/internal/getById")
    Result<Map<String, Object>> getUserById(@RequestParam("userId") Long userId);
}
