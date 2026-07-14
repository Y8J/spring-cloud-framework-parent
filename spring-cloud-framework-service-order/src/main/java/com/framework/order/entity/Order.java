package com.framework.order.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.framework.common.core.base.BaseEntity;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单实体。
 *
 * @author framework
 */
@Getter
@Setter
@TableName("t_order")
public class Order extends BaseEntity {

    /** 订单编号 */
    private String orderNo;

    /** 用户 ID */
    private Long userId;

    /** 商品 ID */
    private Long goodsId;

    /** 商品名称（冗余，防止商品被删除后无数据） */
    private String goodsName;

    /** 购买数量 */
    private Integer quantity;

    /** 商品单价 */
    private BigDecimal unitPrice;

    /** 订单总金额 */
    private BigDecimal totalAmount;

    /** 订单状态：0-待支付，1-已支付，2-已发货，3-已完成，4-已取消 */
    private Integer orderStatus;

    /** 支付时间 */
    private LocalDateTime payTime;

    /** 发货时间 */
    private LocalDateTime deliveryTime;

    /** 完成时间 */
    private LocalDateTime completeTime;

    /** 取消时间 */
    private LocalDateTime cancelTime;

    /** 收货地址 */
    @TableField("address")
    private String address;

    /** 备注 */
    @TableField("remark")
    private String remark;
}
