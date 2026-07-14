-- =============================================
-- framework_ai 数据库初始化脚本
-- =============================================

CREATE DATABASE IF NOT EXISTS `framework_ai`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE `framework_ai`;

-- AI 提示词模板表
DROP TABLE IF EXISTS `ai_prompt_template`;
CREATE TABLE `ai_prompt_template` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `template_name` VARCHAR(128) NOT NULL COMMENT '模板名称',
    `template_code` VARCHAR(64) NOT NULL COMMENT '模板编码',
    `content` TEXT NOT NULL COMMENT '模板内容（支持 {variable} 占位符）',
    `description` VARCHAR(512) DEFAULT NULL COMMENT '模板描述',
    `status` TINYINT DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_template_code` (`template_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI 提示词模板表';

-- AI 对话记录表
DROP TABLE IF EXISTS `ai_conversation`;
CREATE TABLE `ai_conversation` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id` BIGINT NOT NULL COMMENT '用户 ID',
    `session_id` VARCHAR(64) NOT NULL COMMENT '会话 ID',
    `user_message` TEXT COMMENT '用户输入内容',
    `ai_response` TEXT COMMENT 'AI 回复内容',
    `template_id` BIGINT DEFAULT NULL COMMENT '使用的提示词模板 ID',
    `model_name` VARCHAR(64) DEFAULT NULL COMMENT '使用的模型名称',
    `remark` VARCHAR(512) DEFAULT NULL COMMENT '备注',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_session_id` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI 对话记录表';

-- 初始模板数据
INSERT INTO `ai_prompt_template` (`id`, `template_name`, `template_code`, `content`, `description`, `status`) VALUES
(1, '通用翻译', 'translate', '请将以下内容翻译为{language}：\n{text}', '通用翻译模板，支持中英文互译', 1),
(2, '代码解释', 'code-explain', '请解释以下{language}代码的功能：\n```{language}\n{code}\n```', '代码解释模板', 1),
(3, '文档摘要', 'summary', '请对以下文档内容进行摘要，不超过{max_length}字：\n{content}', '文档摘要模板', 1);
