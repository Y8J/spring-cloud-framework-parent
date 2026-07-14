-- =============================================
-- framework_user 数据库初始化脚本
-- =============================================

CREATE DATABASE IF NOT EXISTS `framework_user`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE `framework_user`;

-- 系统用户表
DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `username` VARCHAR(64) NOT NULL COMMENT '用户名',
    `password` VARCHAR(256) NOT NULL COMMENT '密码（BCrypt 加密）',
    `nickname` VARCHAR(64) DEFAULT NULL COMMENT '昵称',
    `email` VARCHAR(128) DEFAULT NULL COMMENT '邮箱',
    `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号',
    `avatar` VARCHAR(512) DEFAULT NULL COMMENT '头像 URL',
    `status` TINYINT DEFAULT 1 COMMENT '状态：0-禁用，1-正常',
    `remark` VARCHAR(512) DEFAULT NULL COMMENT '备注',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统用户表';

-- 系统角色表
DROP TABLE IF EXISTS `sys_role`;
CREATE TABLE `sys_role` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `role_code` VARCHAR(64) NOT NULL COMMENT '角色编码',
    `role_name` VARCHAR(64) NOT NULL COMMENT '角色名称',
    `remark` VARCHAR(512) DEFAULT NULL COMMENT '角色描述',
    `status` TINYINT DEFAULT 1 COMMENT '状态：0-禁用，1-正常',
    `sort` INT DEFAULT 0 COMMENT '排序',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统角色表';

-- 系统菜单/权限表
DROP TABLE IF EXISTS `sys_menu`;
CREATE TABLE `sys_menu` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `parent_id` BIGINT DEFAULT 0 COMMENT '父菜单 ID，0 为根节点',
    `menu_name` VARCHAR(64) NOT NULL COMMENT '菜单名称',
    `menu_type` TINYINT DEFAULT 1 COMMENT '菜单类型：0-目录，1-菜单，2-按钮',
    `path` VARCHAR(256) DEFAULT NULL COMMENT '路由路径',
    `component` VARCHAR(256) DEFAULT NULL COMMENT '组件路径',
    `perms` VARCHAR(128) DEFAULT NULL COMMENT '权限标识',
    `icon` VARCHAR(64) DEFAULT NULL COMMENT '菜单图标',
    `sort` INT DEFAULT 0 COMMENT '排序',
    `visible` TINYINT DEFAULT 1 COMMENT '状态：0-隐藏，1-显示',
    `remark` VARCHAR(512) DEFAULT NULL COMMENT '备注',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统菜单/权限表';

-- 用户-角色关联表
DROP TABLE IF EXISTS `sys_user_role`;
CREATE TABLE `sys_user_role` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id` BIGINT NOT NULL COMMENT '用户 ID',
    `role_id` BIGINT NOT NULL COMMENT '角色 ID',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_role_id` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户-角色关联表';

-- 角色-菜单关联表
DROP TABLE IF EXISTS `sys_role_menu`;
CREATE TABLE `sys_role_menu` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `role_id` BIGINT NOT NULL COMMENT '角色 ID',
    `menu_id` BIGINT NOT NULL COMMENT '菜单 ID',
    PRIMARY KEY (`id`),
    KEY `idx_role_id` (`role_id`),
    KEY `idx_menu_id` (`menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色-菜单关联表';

-- =============================================
-- 初始数据
-- =============================================

-- 密码为 BCrypt 加密后的 "123456"
INSERT INTO `sys_user` (`id`, `username`, `password`, `nickname`, `status`) VALUES
(1, 'admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', '超级管理员', 1);

-- 角色
INSERT INTO `sys_role` (`id`, `role_code`, `role_name`, `sort`) VALUES
(1, 'admin', '超级管理员', 1),
(2, 'user', '普通用户', 2);

-- 用户-角色关联
INSERT INTO `sys_user_role` (`user_id`, `role_id`) VALUES (1, 1);

-- 菜单（两级结构）
INSERT INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `component`, `perms`, `icon`, `sort`) VALUES
-- 一级目录
(1, 0, '系统管理', 0, '/system', NULL, NULL, 'Setting', 1),
(2, 0, '商品管理', 0, '/goods', NULL, NULL, 'Goods', 2),
(3, 0, '订单管理', 0, '/order', NULL, NULL, 'List', 3),
(4, 0, 'AI 管理', 0, '/ai', NULL, NULL, 'Cpu', 4),
-- 二级菜单
(11, 1, '用户管理', 1, '/system/user', 'system/user/index', 'sys:user:list', 'User', 1),
(12, 1, '角色管理', 1, '/system/role', 'system/role/index', 'sys:role:list', 'Avatar', 2),
(13, 1, '菜单管理', 1, '/system/menu', 'system/menu/index', 'sys:menu:list', 'Menu', 3),
(21, 2, '商品列表', 1, '/goods/list', 'goods/list/index', 'goods:list', 'Goods', 1),
(31, 3, '订单列表', 1, '/order/list', 'order/list/index', 'order:list', 'List', 1),
(41, 4, '模板管理', 1, '/ai/template', 'ai/template/index', 'ai:template:list', 'Document', 1),
(42, 4, '对话日志', 1, '/ai/log', 'ai/log/index', 'ai:log:list', 'ChatLineSquare', 2),
-- 按钮权限
(100, 11, '新增用户', 2, NULL, NULL, 'sys:user:add', NULL, 1),
(101, 11, '编辑用户', 2, NULL, NULL, 'sys:user:edit', NULL, 2),
(102, 11, '删除用户', 2, NULL, NULL, 'sys:user:delete', NULL, 3),
(103, 12, '新增角色', 2, NULL, NULL, 'sys:role:add', NULL, 1),
(104, 12, '编辑角色', 2, NULL, NULL, 'sys:role:edit', NULL, 2),
(105, 12, '删除角色', 2, NULL, NULL, 'sys:role:delete', NULL, 3),
(106, 13, '新增菜单', 2, NULL, NULL, 'sys:menu:add', NULL, 1),
(107, 13, '编辑菜单', 2, NULL, NULL, 'sys:menu:edit', NULL, 2),
(108, 13, '删除菜单', 2, NULL, NULL, 'sys:menu:delete', NULL, 3),
(109, 21, '新增商品', 2, NULL, NULL, 'goods:add', NULL, 1),
(110, 21, '编辑商品', 2, NULL, NULL, 'goods:edit', NULL, 2),
(111, 21, '删除商品', 2, NULL, NULL, 'goods:delete', NULL, 3),
(112, 31, '编辑订单', 2, NULL, NULL, 'order:edit', NULL, 1),
(113, 41, '新增模板', 2, NULL, NULL, 'ai:template:add', NULL, 1),
(114, 41, '编辑模板', 2, NULL, NULL, 'ai:template:edit', NULL, 2),
(115, 41, '删除模板', 2, NULL, NULL, 'ai:template:delete', NULL, 3);

-- 角色-菜单关联（admin 拥有所有权限）
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES
(1, 1), (1, 2), (1, 3), (1, 4),
(1, 11), (1, 12), (1, 13), (1, 21), (1, 31), (1, 41), (1, 42),
(1, 100), (1, 101), (1, 102), (1, 103), (1, 104), (1, 105),
(1, 106), (1, 107), (1, 108), (1, 109), (1, 110), (1, 111),
(1, 112), (1, 113), (1, 114), (1, 115);

-- 角色-菜单关联（user 普通用户拥有菜单查看权限，无按钮级增删改权限）
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES
(2, 1), (2, 2), (2, 3), (2, 4),
(2, 11), (2, 12), (2, 13), (2, 21), (2, 31), (2, 41), (2, 42);
