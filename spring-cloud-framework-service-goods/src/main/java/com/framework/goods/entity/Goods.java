package com.framework.goods.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.framework.common.core.base.BaseEntity;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 商品实体。
 *
 * @author framework
 */
@Getter
@Setter
@TableName("goods")
public class Goods extends BaseEntity {

    /** 商品名称 */
    private String goodsName;

    /** 商品编码 */
    private String goodsCode;

    /** 商品分类 ID */
    private Long categoryId;

    /** 商品图片 */
    private String image;

    /** 商品描述 */
    @TableField("description")
    private String description;

    /** 销售价格 */
    private BigDecimal price;

    /** 库存数量 */
    private Integer stock;

    /** 状态：0-下架，1-上架 */
    private Integer status;

    /** 备注 */
    @TableField("remark")
    private String remark;
}
