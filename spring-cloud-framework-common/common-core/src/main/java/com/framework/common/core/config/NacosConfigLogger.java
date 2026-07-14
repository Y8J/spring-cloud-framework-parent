package com.framework.common.core.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.cloud.context.environment.EnvironmentChangeEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.TreeSet;

/**
 * Nacos 配置加载日志监听器。
 *
 * <p>在应用启动完成和 Nacos 配置动态刷新时，打印当前加载的配置 key-value，
 * 方便开发排查配置是否正确加载。
 *
 * @author framework
 */
@Component
public class NacosConfigLogger implements ApplicationListener<ApplicationReadyEvent> {

    private static final Logger log = LoggerFactory.getLogger(NacosConfigLogger.class);

    private final ConfigurableEnvironment environment;

    public NacosConfigLogger(ConfigurableEnvironment environment) {
        this.environment = environment;
    }

    /**
     * 应用启动完成后打印当前 Environment 中的配置项。
     */
    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        printConfigSnapshot("应用启动完成，Nacos 配置加载情况");
    }

    /**
     * Nacos 检测到配置变更并更新 Environment 后，打印变更的 key。
     */
    @EventListener
    public void onEnvironmentChange(EnvironmentChangeEvent event) {
        Set<String> changedKeys = event.getKeys();
        if (changedKeys == null || changedKeys.isEmpty()) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("\n");
        sb.append("╔══════════════════════════════════════════════════════════════════════════════╗\n");
        sb.append("║  Nacos 配置变更检测到，以下 key 已更新：\n");
        sb.append("╠══════════════════════════════════════════════════════════════════════════════╣\n");
        for (String key : changedKeys) {
            String value = environment.getProperty(key);
            sb.append(String.format("║  %-40s = %s%n", truncate(key, 40), value));
        }
        sb.append("╠══════════════════════════════════════════════════════════════════════════════╣\n");
        sb.append(String.format("║  共 %d 项配置发生变更%n", changedKeys.size()));
        sb.append("╚══════════════════════════════════════════════════════════════════════════════╝");
        log.info(sb.toString());
    }

    /**
     * 打印当前 Environment 中所有配置项的 key-value。
     */
    private void printConfigSnapshot(String title) {
        Set<String> keys = new TreeSet<>();
        for (PropertySource<?> ps : environment.getPropertySources()) {
            if (ps instanceof EnumerablePropertySource) {
                String[] names = ((EnumerablePropertySource<?>) ps).getPropertyNames();
                for (String name : names) {
                    keys.add(name);
                }
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("\n");
        sb.append("╔══════════════════════════════════════════════════════════════════════════════╗\n");
        sb.append("║  ").append(title).append("\n");
        sb.append("╠══════════════════════════════════════════════════════════════════════════════╣\n");

        int count = 0;
        for (String key : keys) {
            // 过滤掉系统级和内部属性，只打印业务相关配置
            if (isInternalKey(key)) {
                continue;
            }
            String value = environment.getProperty(key);
            sb.append(String.format("║  %-40s = %s%n", truncate(key, 40), value));
            count++;
        }

        sb.append("╠══════════════════════════════════════════════════════════════════════════════╣\n");
        sb.append(String.format("║  共加载 %d 项配置%n", count));
        sb.append("╚══════════════════════════════════════════════════════════════════════════════╝");

        log.info(sb.toString());
    }

    /**
     * 判断是否为系统内部属性，这些属性不需要打印。
     */
    private boolean isInternalKey(String key) {
        return key.startsWith("java.")
                || key.startsWith("sun.")
                || key.startsWith("os.")
                || key.startsWith("user.")
                || key.startsWith("file.")
                || key.startsWith("path.")
                || key.startsWith("line.")
                || key.startsWith("awt.")
                || key.startsWith("spring.boot.admin")
                || key.startsWith("spring.application")
                || key.startsWith("spring.cloud.nacos")
                || key.startsWith("spring.cloud.loadbalancer")
                || key.startsWith("spring.cloud.compatibility")
                || key.startsWith("spring.main")
                || key.startsWith("spring.lifecycle")
                || key.startsWith("spring.jmx")
                || key.startsWith("spring.mvc")
                || key.startsWith("spring.servlet")
                || key.startsWith("spring.jackson")
                || key.startsWith("spring.messages")
                || key.startsWith("spring.task")
                || key.startsWith("spring.threads")
                || key.startsWith("spring.output")
                || key.startsWith("spring.info")
                || key.startsWith("spring.config")
                || key.startsWith("spring.codec")
                || key.startsWith("spring.freemarker")
                || key.startsWith("spring.groovy")
                || key.startsWith("spring.h2")
                || key.startsWith("spring.mustache")
                || key.startsWith("spring.thymeleaf")
                || key.startsWith("spring.webservices")
                || key.startsWith("spring.sql")
                || key.startsWith("spring.flyway")
                || key.startsWith("spring.liquibase")
                || key.startsWith("spring.quartz")
                || key.startsWith("spring.batch")
                || key.startsWith("spring.integration")
                || key.startsWith("spring.activemq")
                || key.startsWith("spring.artemis")
                || key.startsWith("spring.jms")
                || key.startsWith("spring.kafka")
                || key.startsWith("spring.rabbitmq")
                || key.startsWith("spring.couchbase")
                || key.startsWith("spring.elasticsearch")
                || key.startsWith("spring.influx")
                || key.startsWith("spring.ldap")
                || key.startsWith("spring.mongodb")
                || key.startsWith("spring.neo4j")
                || key.startsWith("spring.r2dbc")
                || key.startsWith("spring.cassandra")
                || key.startsWith("spring.data")
                || key.startsWith("spring.dao")
                || key.startsWith("spring.jpa")
                || key.startsWith("spring.jta")
                || key.startsWith("spring.transaction")
                || key.startsWith("spring.hateoas")
                || key.startsWith("spring.security")
                || key.startsWith("spring.session")
                || key.startsWith("spring.web")
                || key.startsWith("spring.resources")
                || key.startsWith("server.")
                || key.startsWith("management.")
                || key.startsWith("logging.")
                || key.startsWith("catalina.")
                || key.startsWith("tomcat.")
                || key.startsWith("PID")
                || key.startsWith("com.sun")
                || key.startsWith("jdk.")
                || key.startsWith("javax.")
                || key.startsWith("feign.")
                || key.startsWith("ribbon.")
                || key.startsWith("hystrix.")
                || key.startsWith("zuul.")
                || key.startsWith("eureka.")
                || key.startsWith("sleuth.")
                || key.startsWith("zipkin.")
                || key.startsWith("info.")
                || key.startsWith("error.")
                || key.startsWith("trace.")
                || key.startsWith("mybatis-plus.configuration.")
                || key.startsWith("mybatis-plus.global-config.")
                || key.startsWith("mybatis-plus.mapper-locations")
                || key.startsWith("mybatis-plus.type-aliases-package")
                || key.startsWith("mybatis-plus.type-handlers-package")
                || key.startsWith("mybatis-plus.type-enums-package");
    }

    /**
     * 截断过长的 key，避免输出格式错乱。
     */
    private String truncate(String str, int maxLen) {
        if (str.length() <= maxLen) {
            return str;
        }
        return str.substring(0, maxLen - 3) + "...";
    }
}
