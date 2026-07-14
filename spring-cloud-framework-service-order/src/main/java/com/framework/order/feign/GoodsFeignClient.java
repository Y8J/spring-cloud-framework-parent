package com.framework.order.feign;

import com.framework.common.core.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

/**
 * 商品服务 Feign 客户端，用于校验商品和扣减库存。
 *
 * @author framework
 */
@FeignClient(name = "spring-cloud-framework-service-goods", path = "/goods")
public interface GoodsFeignClient {

    /**
     * 查询商品信息。
     */
    @GetMapping("/internal/getById")
    Result<Map<String, Object>> getGoodsById(@RequestParam("goodsId") Long goodsId);

    /**
     * 扣减库存。
     */
    @PostMapping("/internal/deductStock")
    Result<Boolean> deductStock(@RequestBody Map<String, Object> request);
}
