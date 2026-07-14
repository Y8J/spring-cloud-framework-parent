package com.framework.goods.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.framework.goods.entity.Goods;
import org.apache.ibatis.annotations.Mapper;

/**
 * 商品 Mapper。
 *
 * @author framework
 */
@Mapper
public interface GoodsMapper extends BaseMapper<Goods> {
}
