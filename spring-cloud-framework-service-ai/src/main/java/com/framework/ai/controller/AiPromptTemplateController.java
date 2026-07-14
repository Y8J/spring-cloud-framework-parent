package com.framework.ai.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.framework.ai.entity.AiPromptTemplate;
import com.framework.ai.service.AiPromptTemplateService;
import com.framework.common.core.result.Result;
import com.framework.common.security.annotation.PreAuthorizePerm;
import org.springframework.web.bind.annotation.*;

/**
 * AI 提示词模板管理控制器。
 *
 * @author framework
 */
@RestController
@RequestMapping("/ai/template")
public class AiPromptTemplateController {

    private final AiPromptTemplateService templateService;

    public AiPromptTemplateController(AiPromptTemplateService templateService) {
        this.templateService = templateService;
    }

    /**
     * 分页查询模板列表。
     */
    @GetMapping("/page")
    @PreAuthorizePerm("ai:template:list")
    public Result<Page<AiPromptTemplate>> pageTemplates(
            @RequestParam(name = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(name = "pageSize", defaultValue = "10") int pageSize,
            @RequestParam(name = "keyword", required = false) String keyword) {
        return Result.success(templateService.pageTemplates(pageNum, pageSize, keyword));
    }

    /**
     * 根据 ID 查询模板详情。
     */
    @GetMapping("/{id}")
    @PreAuthorizePerm("ai:template:list")
    public Result<AiPromptTemplate> getTemplateById(@PathVariable(name = "id") Long id) {
        return Result.success(templateService.getById(id));
    }

    /**
     * 新增模板。
     */
    @PostMapping
    @PreAuthorizePerm("ai:template:add")
    public Result<Void> addTemplate(@RequestBody AiPromptTemplate template) {
        templateService.addTemplate(template);
        return Result.success();
    }

    /**
     * 更新模板。
     */
    @PutMapping
    @PreAuthorizePerm("ai:template:edit")
    public Result<Void> updateTemplate(@RequestBody AiPromptTemplate template) {
        templateService.updateById(template);
        return Result.success();
    }

    /**
     * 删除模板。
     */
    @DeleteMapping("/{id}")
    @PreAuthorizePerm("ai:template:delete")
    public Result<Void> deleteTemplate(@PathVariable(name = "id") Long id) {
        templateService.removeById(id);
        return Result.success();
    }
}
