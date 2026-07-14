package com.framework.goods;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 商品服务启动类。
 *
 * <p>提供商品 CRUD、上下架、库存管理、Redis 缓存等功能。
 *
 * @author framework
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableCaching
@MapperScan("com.framework.goods.mapper")
public class GoodsServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(GoodsServiceApplication.class, args);
    }
}
