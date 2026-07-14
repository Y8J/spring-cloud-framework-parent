package com.framework.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.framework.ai.entity.AiConversation;
import com.framework.ai.mapper.AiConversationMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * AI 对话记录服务。
 *
 * @author framework
 */
@Slf4j
@Service
public class AiConversationService extends ServiceImpl<AiConversationMapper, AiConversation> {

    /**
     * 保存对话记录。
     */
    public AiConversation saveConversation(Long userId, String sessionId,
                                            String userMessage, String aiResponse,
                                            Long templateId, String modelName) {
        AiConversation conversation = new AiConversation();
        conversation.setUserId(userId);
        conversation.setSessionId(sessionId);
        conversation.setUserMessage(userMessage);
        conversation.setAiResponse(aiResponse);
        conversation.setTemplateId(templateId);
        conversation.setModelName(modelName);
        this.save(conversation);
        return conversation;
    }

    /**
     * 分页查询对话记录。
     */
    public Page<AiConversation> pageConversations(int pageNum, int pageSize,
                                                   Long userId, String sessionId) {
        Page<AiConversation> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<AiConversation> wrapper = new LambdaQueryWrapper<>();
        if (userId != null) {
            wrapper.eq(AiConversation::getUserId, userId);
        }
        if (sessionId != null && !sessionId.isEmpty()) {
            wrapper.eq(AiConversation::getSessionId, sessionId);
        }
        wrapper.orderByAsc(AiConversation::getCreateTime);
        return this.page(page, wrapper);
    }

    /**
     * 查询指定会话的对话历史。
     */
    public java.util.List<AiConversation> getSessionHistory(String sessionId) {
        LambdaQueryWrapper<AiConversation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AiConversation::getSessionId, sessionId)
                .orderByAsc(AiConversation::getCreateTime);
        return this.list(wrapper);
    }
}
