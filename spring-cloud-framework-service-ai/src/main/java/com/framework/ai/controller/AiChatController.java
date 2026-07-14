package com.framework.ai.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.framework.ai.entity.AiConversation;
import com.framework.ai.entity.AiPromptTemplate;
import com.framework.ai.service.AiConversationService;
import com.framework.ai.service.AiPromptTemplateService;
import com.framework.common.core.result.Result;
import com.framework.common.security.util.SecurityUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

/**
 * AI 对话控制器，提供同步对话和 SSE 流式对话接口。
 *
 * @author framework
 */
@Slf4j
@RestController
@RequestMapping("/ai")
public class AiChatController {

    private final AiPromptTemplateService templateService;
    private final AiConversationService conversationService;

    public AiChatController(AiPromptTemplateService templateService,
                            AiConversationService conversationService) {
        this.templateService = templateService;
        this.conversationService = conversationService;
    }

    /**
     * 同步对话接口。
     *
     * <p>支持通过 templateCode 使用预定义模板，或直接发送消息。
     *
     * @param request 包含 message、templateCode（可选）、variables（可选）、sessionId（可选）
     * @return AI 回复
     */
    @PostMapping("/chat")
    public Result<Map<String, Object>> chat(@RequestBody Map<String, Object> request) {
        Long userId = SecurityUtil.getCurrentUserId();
        String message = (String) request.get("message");
        String templateCode = (String) request.get("templateCode");
        @SuppressWarnings("unchecked")
        Map<String, String> variables = (Map<String, String>) request.get("variables");
        String sessionId = (String) request.getOrDefault("sessionId", UUID.randomUUID().toString());

        if (message == null && templateCode == null) {
            return Result.fail("message 和 templateCode 至少需要一个");
        }

        // 处理模板渲染
        String prompt = message;
        Long templateId = null;
        if (templateCode != null) {
            AiPromptTemplate template = templateService.getByCode(templateCode);
            if (template == null) {
                return Result.fail("提示词模板不存在或已禁用: " + templateCode);
            }
            prompt = templateService.renderTemplate(template.getContent(), variables);
            templateId = template.getId();
        }

        // AI 对话调用（实际接入 Spring AI Alibaba 的 ChatClient）
        String aiResponse = callAiModel(prompt);

        // 保存对话记录
        AiConversation conversation = conversationService.saveConversation(
                userId, sessionId, message != null ? message : prompt, aiResponse, templateId, "qwen-turbo");

        Map<String, Object> result = new java.util.HashMap<>();
        result.put("sessionId", sessionId);
        result.put("response", aiResponse);
        result.put("conversationId", conversation.getId());

        return Result.success(result);
    }

    /**
     * 查询对话历史（兼容旧路径）。
     */
    @GetMapping("/conversations")
    public Result<Object> getConversations(
            @RequestParam(name = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(name = "pageSize", defaultValue = "20") int pageSize,
            @RequestParam(name = "sessionId", required = false) String sessionId) {
        Long userId = SecurityUtil.getCurrentUserId();
        return Result.success(conversationService.pageConversations(pageNum, pageSize, userId, sessionId));
    }

    /**
     * 分页查询 AI 对话记录（管理后台使用）。
     */
    @GetMapping("/conversation/page")
    public Result<Page<AiConversation>> pageConversations(
            @RequestParam(name = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(name = "pageSize", defaultValue = "10") int pageSize,
            @RequestParam(name = "title", required = false) String title,
            @RequestParam(name = "userId", required = false) Long userId,
            @RequestParam(name = "startDate", required = false) String startDate,
            @RequestParam(name = "endDate", required = false) String endDate) {
        Long currentUserId = SecurityUtil.getCurrentUserId();
        return Result.success(conversationService.pageConversations(pageNum, pageSize,
                userId != null ? userId : currentUserId, null));
    }

    /**
     * 查询 AI 对话详情。
     */
    @GetMapping("/conversation/{id}")
    public Result<AiConversation> getConversationDetail(@PathVariable(name = "id") Long id) {
        AiConversation conversation = conversationService.getById(id);
        if (conversation == null) {
            return Result.fail("对话记录不存在");
        }
        return Result.success(conversation);
    }

    /**
     * 调用 AI 模型（占位实现，实际接入 Spring AI Alibaba ChatClient）。
     *
     * <p>实际项目中替换为 ChatClient.call(prompt) 或 ChatClient.stream(prompt)。
     */
    private String callAiModel(String prompt) {
        // TODO: 接入 Spring AI Alibaba ChatClient 进行实际 AI 调用
        // return chatClient.call(prompt);
        return "您好！我已收到您的消息：" + prompt + "\n这是 AI 模型的模拟回复，实际接入 Spring AI Alibaba 后将返回真实 AI 回复。";
    }
}
