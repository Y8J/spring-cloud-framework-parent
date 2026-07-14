package com.framework.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.framework.ai.entity.AiConversation;
import org.apache.ibatis.annotations.Mapper;

/**
 * AI 对话记录 Mapper。
 *
 * @author framework
 */
@Mapper
public interface AiConversationMapper extends BaseMapper<AiConversation> {
}
