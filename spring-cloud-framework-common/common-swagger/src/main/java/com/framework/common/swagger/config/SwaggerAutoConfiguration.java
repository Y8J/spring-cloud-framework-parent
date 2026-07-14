package com.framework.common.swagger.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j / SpringDoc 自动配置。
 *
 * @author framework
 */
@Configuration
public class SwaggerAutoConfiguration {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Spring Cloud Framework API")
                        .version("1.0.0")
                        .description("Spring Cloud Alibaba 微服务通用框架 API 文档"));
    }
}
