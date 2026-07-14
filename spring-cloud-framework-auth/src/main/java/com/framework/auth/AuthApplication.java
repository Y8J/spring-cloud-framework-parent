package com.framework.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 认证服务启动类。
 *
 * <p>负责用户登录、Token 签发/刷新、退出登录等认证相关功能。
 * <p>Auth 服务不直接操作数据库，通过 Feign 调用 user-service 获取用户数据，
 * 仅使用 Redis 做 Token 黑名单和登录失败计数。
 *
 * @author framework
 */
@SpringBootApplication(
        scanBasePackages = {
                "com.framework.auth",
                "com.framework.common.security"
        },
        exclude = {DataSourceAutoConfiguration.class}
)
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.framework.auth.feign")
public class AuthApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthApplication.class, args);
    }
}
