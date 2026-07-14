package com.framework.goods.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.framework.common.core.result.Result;
import com.framework.common.security.annotation.PreAuthorizePerm;
import com.framework.goods.entity.Goods;
import com.framework.goods.service.GoodsService;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 商品管理控制器，提供商品 CRUD、上下架功能。
 *
 * @author framework
 */
@RestController
@RequestMapping("/goods")
public class GoodsController {

    private final GoodsService goodsService;

    public GoodsController(GoodsService goodsService) {
        this.goodsService = goodsService;
    }

    /**
     * 根据 ID 查询商品详情。
     */
    @GetMapping("/{id}")
    public Result<Goods> getGoodsById(@PathVariable(name = "id") Long id) {
        return Result.success(goodsService.getGoodsById(id));
    }

    /**
     * 分页查询商品列表，支持按名称、状态筛选。
     */
    @GetMapping("/page")
    @PreAuthorizePerm("goods:list")
    public Result<Page<Goods>> pageGoods(
            @RequestParam(name = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(name = "pageSize", defaultValue = "10") int pageSize,
            @RequestParam(name = "goodsName", required = false) String goodsName,
            @RequestParam(name = "status", required = false) Integer status) {
        return Result.success(goodsService.pageGoods(pageNum, pageSize, goodsName, status));
    }

    /**
     * 新增商品。
     */
    @PostMapping
    @PreAuthorizePerm("goods:add")
    public Result<Void> addGoods(@RequestBody Goods goods) {
        goodsService.addGoods(goods);
        return Result.success();
    }

    /**
     * 更新商品。
     */
    @PutMapping("/{id}")
    @PreAuthorizePerm("goods:edit")
    public Result<Void> updateGoods(@PathVariable(name = "id") Long id, @RequestBody Goods goods) {
        goodsService.updateGoods(id, goods);
        return Result.success();
    }

    /**
     * 删除商品（逻辑删除）。
     */
    @DeleteMapping("/{id}")
    @PreAuthorizePerm("goods:delete")
    public Result<Void> deleteGoods(@PathVariable(name = "id") Long id) {
        goodsService.removeById(id);
        return Result.success();
    }

    /**
     * 切换商品上架/下架状态。
     */
    @PutMapping("/{id}/status")
    @PreAuthorizePerm("goods:edit")
    public Result<Void> toggleGoodsStatus(@PathVariable(name = "id") Long id, @RequestBody Map<String, Integer> body) {
        Integer status = body.get("status");
        if (status == null || (status != 0 && status != 1)) {
            return Result.fail("状态值无效，必须为 0 或 1");
        }
        if (status == 1) {
            goodsService.onShelf(id);
        } else {
            goodsService.offShelf(id);
        }
        return Result.success();
    }

    /**
     * 内部接口：扣减库存，供 order-service 调用。
     */
    @PostMapping("/internal/deductStock")
    public Result<Boolean> internalDeductStock(@RequestBody Map<String, Object> request) {
        Long goodsId = Long.valueOf(request.get("goodsId").toString());
        int quantity = Integer.parseInt(request.get("quantity").toString());
        boolean result = goodsService.deductStock(goodsId, quantity);
        return Result.success(result);
    }

    /**
     * 内部接口：根据 ID 查询商品，供 order-service 调用。
     */
    @GetMapping("/internal/getById")
    public Result<Map<String, Object>> internalGetById(@RequestParam(name = "goodsId") Long goodsId) {
        Goods goods = goodsService.getById(goodsId);
        if (goods == null) {
            return Result.fail("商品不存在");
        }
        Map<String, Object> data = new HashMap<>();
        data.put("id", goods.getId());
        data.put("goodsName", goods.getGoodsName());
        data.put("price", goods.getPrice());
        data.put("stock", goods.getStock());
        data.put("status", goods.getStatus());
        return Result.success(data);
    }
}
