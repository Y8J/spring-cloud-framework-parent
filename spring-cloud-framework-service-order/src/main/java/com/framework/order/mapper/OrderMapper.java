package com.framework.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.framework.order.entity.Order;
import org.apache.ibatis.annotations.Mapper;

/**
 * 订单 Mapper。
 *
 * @author framework
 */
@Mapper
public interface OrderMapper extends BaseMapper<Order> {
}
