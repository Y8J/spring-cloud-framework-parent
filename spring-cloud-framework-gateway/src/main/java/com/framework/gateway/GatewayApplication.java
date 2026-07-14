package com.framework.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Spring Cloud Gateway 网关服务启动类。
 *
 * <p>负责统一入口、路由转发、JWT 认证、CORS 跨域处理。
 *
 * @author framework
 */
@SpringBootApplication(
        scanBasePackages = {
                "com.framework.gateway",
                "com.framework.common.security"
        },
        exclude = {DataSourceAutoConfiguration.class}
)
@EnableDiscoveryClient
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
