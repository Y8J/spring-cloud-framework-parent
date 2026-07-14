package com.framework.goods.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.framework.common.core.exception.BusinessException;
import com.framework.goods.entity.Goods;
import com.framework.goods.mapper.GoodsMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 商品服务。
 *
 * <p>采用 Cache Aside 模式：查询先查缓存，更新/下架时删除缓存。
 *
 * @author framework
 */
@Slf4j
@Service
public class GoodsService extends ServiceImpl<GoodsMapper, Goods> {

    private static final String CACHE_NAME = "goods";

    /**
     * 根据 ID 查询商品（优先从缓存读取）。
     */
    @Cacheable(value = CACHE_NAME, key = "#a0", unless = "#result == null")
    public Goods getGoodsById(Long id) {
        return this.getById(id);
    }

    /**
     * 分页查询商品列表。
     */
    public Page<Goods> pageGoods(int pageNum, int pageSize, String keyword, Integer status) {
        Page<Goods> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<Goods> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isEmpty()) {
            wrapper.and(w -> w.like(Goods::getGoodsName, keyword)
                    .or().like(Goods::getGoodsCode, keyword));
        }
        if (status != null) {
            wrapper.eq(Goods::getStatus, status);
        }
        wrapper.orderByDesc(Goods::getCreateTime);
        return this.page(page, wrapper);
    }

    /**
     * 新增商品。
     */
    public void addGoods(Goods goods) {
        // 校验商品编码唯一
        LambdaQueryWrapper<Goods> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Goods::getGoodsCode, goods.getGoodsCode());
        if (this.count(wrapper) > 0) {
            throw new BusinessException("商品编码已存在");
        }
        this.save(goods);
        log.info("新增商品: {}", goods.getGoodsName());
    }

    /**
     * 更新商品信息（删除缓存）。
     *
     * @param id    商品 ID
     * @param goods 商品信息
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "#a0")
    public void updateGoods(Long id, Goods goods) {
        goods.setId(id);
        this.updateById(goods);
        log.info("更新商品: {}", goods.getGoodsName());
    }

    /**
     * 商品上架。
     */
    @CacheEvict(value = CACHE_NAME, key = "#a0")
    public void onShelf(Long id) {
        Goods goods = new Goods();
        goods.setId(id);
        goods.setStatus(1);
        this.updateById(goods);
        log.info("商品上架: id={}", id);
    }

    /**
     * 商品下架（删除缓存）。
     */
    @CacheEvict(value = CACHE_NAME, key = "#a0")
    public void offShelf(Long id) {
        Goods goods = new Goods();
        goods.setId(id);
        goods.setStatus(0);
        this.updateById(goods);
        log.info("商品下架: id={}", id);
    }

    /**
     * 扣减库存（订单服务调用）。
     *
     * @param goodsId 商品 ID
     * @param quantity 扣减数量
     * @return 是否扣减成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deductStock(Long goodsId, int quantity) {
        Goods goods = this.getById(goodsId);
        if (goods == null || goods.getStatus() != 1) {
            throw new BusinessException("商品不存在或已下架");
        }
        if (goods.getStock() < quantity) {
            throw new BusinessException("库存不足，当前库存: " + goods.getStock());
        }
        goods.setStock(goods.getStock() - quantity);
        boolean result = this.updateById(goods);
        if (result) {
            log.info("扣减库存成功: goodsId={}, quantity={}, remaining={}", goodsId, quantity, goods.getStock());
        }
        return result;
    }
}
