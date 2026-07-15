package com.framework.user.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

/**
 * User 相关业务配置（第三组），支持 Nacos 动态刷新。
 *
 * <p>配置前缀为 {@code user-related3}，对应 Nacos 上 {@code user-related-configuration.yml} 中
 * {@code user-related3} 下的属性。当 Nacos 配置变更时，本配置类会自动刷新。
 *
 * @author framework
 */
@Data
@Component
@RefreshScope
@ConfigurationProperties(prefix = "user-related3")
public class UserRelated3Config {

    /**
     * 日志开关：是否在 /internal/getByUsername 调用时打印详细日志，默认 false。
     */
    private boolean yhLog = false;

    /**
     * 日志级别：simple（简要）/ detail（详细），默认 simple。
     */
    private String yhLevel = "simple";

    /**
     * 自定义问候语，默认空。
     */
    private String greeting = "";
}
