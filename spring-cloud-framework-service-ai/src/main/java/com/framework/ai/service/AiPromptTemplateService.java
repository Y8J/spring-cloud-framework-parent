package com.framework.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.framework.ai.entity.AiPromptTemplate;
import com.framework.ai.mapper.AiPromptTemplateMapper;
import com.framework.common.core.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI 提示词模板服务。
 *
 * @author framework
 */
@Slf4j
@Service
public class AiPromptTemplateService extends ServiceImpl<AiPromptTemplateMapper, AiPromptTemplate> {

    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\{(\\w+)\\}");

    /**
     * 分页查询模板列表。
     */
    public Page<AiPromptTemplate> pageTemplates(int pageNum, int pageSize, String keyword) {
        Page<AiPromptTemplate> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<AiPromptTemplate> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isEmpty()) {
            wrapper.and(w -> w.like(AiPromptTemplate::getTemplateName, keyword)
                    .or().like(AiPromptTemplate::getTemplateCode, keyword));
        }
        wrapper.orderByDesc(AiPromptTemplate::getCreateTime);
        return this.page(page, wrapper);
    }

    /**
     * 根据编码查询启用的模板。
     */
    public AiPromptTemplate getByCode(String templateCode) {
        LambdaQueryWrapper<AiPromptTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AiPromptTemplate::getTemplateCode, templateCode)
                .eq(AiPromptTemplate::getStatus, 1);
        return this.getOne(wrapper);
    }

    /**
     * 渲染模板：将模板中的 {variable} 替换为实际值。
     *
     * @param templateContent 模板内容
     * @param variables       变量映射
     * @return 渲染后的内容
     */
    public String renderTemplate(String templateContent, Map<String, String> variables) {
        if (templateContent == null || variables == null) {
            return templateContent;
        }
        Matcher matcher = VARIABLE_PATTERN.matcher(templateContent);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String varName = matcher.group(1);
            String replacement = variables.getOrDefault(varName, matcher.group(0));
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    /**
     * 新增模板。
     */
    public void addTemplate(AiPromptTemplate template) {
        LambdaQueryWrapper<AiPromptTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AiPromptTemplate::getTemplateCode, template.getTemplateCode());
        if (this.count(wrapper) > 0) {
            throw new BusinessException("模板编码已存在");
        }
        this.save(template);
        log.info("新增提示词模板: {}", template.getTemplateName());
    }
}
