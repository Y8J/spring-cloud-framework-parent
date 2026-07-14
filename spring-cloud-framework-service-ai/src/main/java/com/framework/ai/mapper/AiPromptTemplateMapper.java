package com.framework.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.framework.ai.entity.AiPromptTemplate;
import org.apache.ibatis.annotations.Mapper;

/**
 * AI 提示词模板 Mapper。
 *
 * @author framework
 */
@Mapper
public interface AiPromptTemplateMapper extends BaseMapper<AiPromptTemplate> {
}
