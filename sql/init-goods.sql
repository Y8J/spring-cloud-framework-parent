-- =============================================
-- framework_goods 数据库初始化脚本
-- =============================================

CREATE DATABASE IF NOT EXISTS `framework_goods`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE `framework_goods`;

-- 商品表
DROP TABLE IF EXISTS `goods`;
CREATE TABLE `goods` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `goods_name` VARCHAR(128) NOT NULL COMMENT '商品名称',
    `goods_code` VARCHAR(64) NOT NULL COMMENT '商品编码',
    `category_id` BIGINT DEFAULT NULL COMMENT '商品分类 ID',
    `image` VARCHAR(512) DEFAULT NULL COMMENT '商品图片',
    `description` TEXT COMMENT '商品描述',
    `price` DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '销售价格',
    `stock` INT NOT NULL DEFAULT 0 COMMENT '库存数量',
    `status` TINYINT DEFAULT 1 COMMENT '状态：0-下架，1-上架',
    `remark` VARCHAR(512) DEFAULT NULL COMMENT '备注',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_goods_code` (`goods_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

-- 测试数据
INSERT INTO `goods` (`id`, `goods_name`, `goods_code`, `price`, `stock`, `status`) VALUES
(1, '测试商品A', 'GOODS-001', 99.00, 100, 1),
(2, '测试商品B', 'GOODS-002', 199.00, 50, 1),
(3, '测试商品C', 'GOODS-003', 299.00, 200, 1);
