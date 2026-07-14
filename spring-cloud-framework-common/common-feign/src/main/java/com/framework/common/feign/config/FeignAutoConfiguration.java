package com.framework.common.feign.config;

import com.framework.common.feign.decoder.FeignErrorDecoder;
import com.framework.common.feign.interceptor.FeignAuthRequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Feign 自动配置，注册请求拦截器和错误解码器。
 *
 * @author framework
 */
@Configuration
public class FeignAutoConfiguration {

    @Bean
    public FeignAuthRequestInterceptor feignAuthRequestInterceptor() {
        return new FeignAuthRequestInterceptor();
    }

    @Bean
    public FeignErrorDecoder feignErrorDecoder() {
        return new FeignErrorDecoder();
    }
}
