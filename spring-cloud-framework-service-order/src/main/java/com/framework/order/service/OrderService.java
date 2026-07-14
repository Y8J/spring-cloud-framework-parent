package com.framework.order.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.framework.common.core.exception.BusinessException;
import com.framework.order.entity.Order;
import com.framework.order.feign.GoodsFeignClient;
import com.framework.order.feign.UserFeignClient;
import com.framework.order.mapper.OrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 订单服务，使用 Redisson 分布式锁保证关键操作的并发安全。
 *
 * @author framework
 */
@Slf4j
@Service
public class OrderService extends ServiceImpl<OrderMapper, Order> {

    private static final String LOCK_ORDER_CREATE = "lock:order:create:";
    private static final String LOCK_ORDER_OPERATE = "lock:order:operate:";
    private static final long LOCK_WAIT_SECONDS = 5;
    private static final long LOCK_LEASE_SECONDS = 10;

    private final GoodsFeignClient goodsFeignClient;
    private final UserFeignClient userFeignClient;
    private final RedissonClient redissonClient;

    public OrderService(GoodsFeignClient goodsFeignClient,
                        UserFeignClient userFeignClient,
                        RedissonClient redissonClient) {
        this.goodsFeignClient = goodsFeignClient;
        this.userFeignClient = userFeignClient;
        this.redissonClient = redissonClient;
    }

    /**
     * 创建订单，使用用户级分布式锁防止重复下单。
     *
     * <p>调用 goods-service 校验商品和库存，然后创建订单。
     */
    @Transactional(rollbackFor = Exception.class)
    public Order createOrder(Long userId, Long goodsId, Integer quantity, String address) {
        String lockKey = LOCK_ORDER_CREATE + userId;
        RLock lock = redissonClient.getLock(lockKey);

        try {
            boolean acquired = lock.tryLock(LOCK_WAIT_SECONDS, LOCK_LEASE_SECONDS, TimeUnit.SECONDS);
            if (!acquired) {
                throw new BusinessException("操作过于频繁，请稍后重试");
            }

            // 通过 Feign 查询商品信息
            com.framework.common.core.result.Result<Map<String, Object>> goodsResult =
                    goodsFeignClient.getGoodsById(goodsId);
            if (goodsResult == null || goodsResult.getData() == null) {
                throw new BusinessException("商品不存在");
            }
            Map<String, Object> goodsData = goodsResult.getData();
            int status = Integer.parseInt(goodsData.get("status").toString());
            if (status != 1) {
                throw new BusinessException("商品已下架");
            }

            String goodsName = (String) goodsData.get("goodsName");
            BigDecimal price = new BigDecimal(goodsData.get("price").toString());

            // 扣减库存
            Map<String, Object> deductRequest = new HashMap<>();
            deductRequest.put("goodsId", goodsId);
            deductRequest.put("quantity", quantity);
            com.framework.common.core.result.Result<Boolean> deductResult =
                    goodsFeignClient.deductStock(deductRequest);

            if (deductResult == null || !Boolean.TRUE.equals(deductResult.getData())) {
                throw new BusinessException("库存扣减失败");
            }

            // 创建订单
            Order order = new Order();
            order.setOrderNo(generateOrderNo());
            order.setUserId(userId);
            order.setGoodsId(goodsId);
            order.setGoodsName(goodsName);
            order.setQuantity(quantity);
            order.setUnitPrice(price);
            order.setTotalAmount(price.multiply(BigDecimal.valueOf(quantity)));
            order.setOrderStatus(0);
            order.setAddress(address);

            this.save(order);
            log.info("订单创建成功: orderNo={}, userId={}, amount={}", order.getOrderNo(), userId, order.getTotalAmount());
            return order;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("系统繁忙，请稍后重试");
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 分页查询订单列表，支持按订单编号、用户 ID、状态筛选。
     */
    public Page<Order> pageOrders(int pageNum, int pageSize, String orderNo, Long userId, Integer orderStatus) {
        Page<Order> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<>();
        if (orderNo != null && !orderNo.isEmpty()) {
            wrapper.like(Order::getOrderNo, orderNo);
        }
        if (userId != null) {
            wrapper.eq(Order::getUserId, userId);
        }
        if (orderStatus != null) {
            wrapper.eq(Order::getOrderStatus, orderStatus);
        }
        wrapper.orderByDesc(Order::getCreateTime);
        return this.page(page, wrapper);
    }

    /**
     * 支付订单（状态 0→1），使用订单级分布式锁。
     */
    @Transactional(rollbackFor = Exception.class)
    public void payOrder(Long orderId) {
        executeWithLock(LOCK_ORDER_OPERATE + orderId, () -> {
            Order order = this.getById(orderId);
            if (order == null) {
                throw new BusinessException("订单不存在");
            }
            if (order.getOrderStatus() != 0) {
                throw new BusinessException("订单状态不正确，无法支付");
            }
            order.setOrderStatus(1);
            order.setPayTime(LocalDateTime.now());
            this.updateById(order);
            log.info("订单支付成功: orderNo={}", order.getOrderNo());
        });
    }

    /**
     * 发货（状态 1→2），使用订单级分布式锁。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deliverOrder(Long orderId) {
        executeWithLock(LOCK_ORDER_OPERATE + orderId, () -> {
            Order order = this.getById(orderId);
            if (order == null) {
                throw new BusinessException("订单不存在");
            }
            if (order.getOrderStatus() != 1) {
                throw new BusinessException("订单状态不正确，无法发货");
            }
            order.setOrderStatus(2);
            order.setDeliveryTime(LocalDateTime.now());
            this.updateById(order);
            log.info("订单发货: orderNo={}", order.getOrderNo());
        });
    }

    /**
     * 完成订单（状态 2→3），使用订单级分布式锁。
     */
    @Transactional(rollbackFor = Exception.class)
    public void completeOrder(Long orderId) {
        executeWithLock(LOCK_ORDER_OPERATE + orderId, () -> {
            Order order = this.getById(orderId);
            if (order == null) {
                throw new BusinessException("订单不存在");
            }
            if (order.getOrderStatus() != 2) {
                throw new BusinessException("订单状态不正确，无法完成");
            }
            order.setOrderStatus(3);
            order.setCompleteTime(LocalDateTime.now());
            this.updateById(order);
            log.info("订单完成: orderNo={}", order.getOrderNo());
        });
    }

    /**
     * 取消订单（状态 0→4），使用订单级分布式锁。
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancelOrder(Long orderId) {
        executeWithLock(LOCK_ORDER_OPERATE + orderId, () -> {
            Order order = this.getById(orderId);
            if (order == null) {
                throw new BusinessException("订单不存在");
            }
            if (order.getOrderStatus() != 0) {
                throw new BusinessException("只能取消待支付的订单");
            }
            order.setOrderStatus(4);
            order.setCancelTime(LocalDateTime.now());
            this.updateById(order);
            log.info("订单取消: orderNo={}", order.getOrderNo());
        });
    }

    /**
     * 生成订单编号：时间戳 + 雪花 ID 后6位。
     */
    private String generateOrderNo() {
        long snowflakeId = IdUtil.getSnowflakeNextId();
        return "ORD" + System.currentTimeMillis() + String.format("%06d", snowflakeId % 1000000);
    }

    /**
     * 使用 Redisson 分布式锁执行订单操作。
     *
     * <p>获取锁失败或执行异常时统一处理，锁在 finally 中安全释放。
     *
     * @param lockKey 锁的 Redis Key
     * @param action  需要加锁执行的操作
     */
    private void executeWithLock(String lockKey, Runnable action) {
        RLock lock = redissonClient.getLock(lockKey);
        try {
            boolean acquired = lock.tryLock(LOCK_WAIT_SECONDS, LOCK_LEASE_SECONDS, TimeUnit.SECONDS);
            if (!acquired) {
                throw new BusinessException("订单操作冲突，请稍后重试");
            }
            action.run();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("系统繁忙，请稍后重试");
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
