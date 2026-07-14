package com.framework.ai.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.framework.common.core.base.BaseEntity;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.Map;

/**
 * AI 对话记录实体。
 *
 * @author framework
 */
@Getter
@Setter
@TableName("ai_conversation")
public class AiConversation extends BaseEntity {

    /** 用户 ID */
    private Long userId;

    /** 会话 ID（同一会话多轮对话共享） */
    private String sessionId;

    /** 用户输入内容 */
    private String userMessage;

    /** AI 回复内容 */
    private String aiResponse;

    /** 使用的提示词模板 ID */
    private Long templateId;

    /** 使用的模型名称 */
    private String modelName;

    /** 备注 */
    @TableField("remark")
    private String remark;

    /** 对话标题（非数据库字段，用于前端展示） */
    @TableField(exist = false)
    private String title;

    /** Token 消耗总数（非数据库字段，用于前端展示） */
    @TableField(exist = false)
    private Integer totalTokens;

    /** 对话消息列表（非数据库字段，用于前端详情展示） */
    @TableField(exist = false)
    private List<Map<String, Object>> messages;
}
