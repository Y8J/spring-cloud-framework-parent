package com.framework.order.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.framework.common.core.result.Result;
import com.framework.common.security.annotation.PreAuthorizePerm;
import com.framework.common.security.util.SecurityUtil;
import com.framework.order.entity.Order;
import com.framework.order.service.OrderService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 订单管理控制器。
 *
 * @author framework
 */
@RestController
@RequestMapping("/order")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * 创建订单。
     */
    @PostMapping
    @PreAuthorizePerm("order:add")
    public Result<Order> createOrder(@RequestBody Map<String, Object> request) {
        Long userId = SecurityUtil.getCurrentUserId();
        Long goodsId = Long.valueOf(request.get("goodsId").toString());
        int quantity = Integer.parseInt(request.get("quantity").toString());
        String address = (String) request.get("address");
        Order order = orderService.createOrder(userId, goodsId, quantity, address);
        return Result.success(order);
    }

    /**
     * 分页查询订单列表，支持按订单编号、用户 ID、状态筛选。
     */
    @GetMapping("/page")
    @PreAuthorizePerm("order:list")
    public Result<Page<Order>> pageOrders(
            @RequestParam(name = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(name = "pageSize", defaultValue = "10") int pageSize,
            @RequestParam(name = "orderNo", required = false) String orderNo,
            @RequestParam(name = "userId", required = false) Long userId,
            @RequestParam(name = "orderStatus", required = false) Integer orderStatus) {
        return Result.success(orderService.pageOrders(pageNum, pageSize, orderNo, userId, orderStatus));
    }

    /**
     * 查询当前用户的订单列表。
     */
    @GetMapping("/myOrders")
    public Result<Page<Order>> myOrders(
            @RequestParam(name = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(name = "pageSize", defaultValue = "10") int pageSize,
            @RequestParam(name = "orderStatus", required = false) Integer orderStatus) {
        Long userId = SecurityUtil.getCurrentUserId();
        return Result.success(orderService.pageOrders(pageNum, pageSize, null, userId, orderStatus));
    }

    /**
     * 根据 ID 查询订单详情。
     */
    @GetMapping("/{id}")
    @PreAuthorizePerm("order:list")
    public Result<Order> getOrderById(@PathVariable(name = "id") Long id) {
        return Result.success(orderService.getById(id));
    }

    /**
     * 支付订单。
     */
    @PutMapping("/{id}/pay")
    public Result<Void> payOrder(@PathVariable(name = "id") Long id) {
        orderService.payOrder(id);
        return Result.success();
    }

    /**
     * 发货。
     */
    @PutMapping("/{id}/deliver")
    @PreAuthorizePerm("order:edit")
    public Result<Void> deliverOrder(@PathVariable(name = "id") Long id) {
        orderService.deliverOrder(id);
        return Result.success();
    }

    /**
     * 完成订单。
     */
    @PutMapping("/{id}/complete")
    @PreAuthorizePerm("order:edit")
    public Result<Void> completeOrder(@PathVariable(name = "id") Long id) {
        orderService.completeOrder(id);
        return Result.success();
    }

    /**
     * 取消订单。
     */
    @PutMapping("/{id}/cancel")
    public Result<Void> cancelOrder(@PathVariable(name = "id") Long id) {
        orderService.cancelOrder(id);
        return Result.success();
    }
}
