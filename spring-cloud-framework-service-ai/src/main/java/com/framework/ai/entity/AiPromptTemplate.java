package com.framework.ai.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.framework.common.core.base.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * AI 提示词模板实体。
 *
 * @author framework
 */
@Getter
@Setter
@TableName("ai_prompt_template")
public class AiPromptTemplate extends BaseEntity {

    /** 模板名称 */
    private String templateName;

    /** 模板编码 */
    private String templateCode;

    /** 模板内容（支持 {variable} 占位符） */
    @TableField("content")
    private String content;

    /** 模板描述 */
    @TableField("description")
    private String description;

    /** 状态：0-禁用，1-启用 */
    private Integer status;
}
