package com.chatai.controller;

import com.chatai.entity.Knowledge;
import com.chatai.entity.KnowledgeChunk;
import com.chatai.service.KnowledgeService;
import com.chatai.entity.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.File;
import java.time.LocalDateTime;
import java.util.List;
import com.chatai.entity.ProductParam;
import com.chatai.service.ProductParamService;
import org.springframework.ai.chat.prompt.ChatOptions;
import java.util.stream.Collectors;
import org.springframework.ai.chat.client.ChatClient;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/knowledge")
public class KnowledgeController {
    private final KnowledgeService knowledgeService;
    private final ProductParamService productParamService;
    private final ChatClient chatClient;
    private final ChatController chatController;

    @Value("${file.upload-dir:uploads}")
    private String uploadDir;
    @Value("${file.access-url-prefix:http://localhost:8080/uploads/}")
    private String accessUrlPrefix;

    public KnowledgeController(KnowledgeService knowledgeService, ProductParamService productParamService, ChatClient chatClient, ChatController chatController) {
        this.knowledgeService = knowledgeService;
        this.productParamService = productParamService;
        this.chatClient = chatClient;
        this.chatController = chatController;
    }

    @PostMapping("/upload")
    public Result uploadKnowledge(@RequestParam("file") MultipartFile file,
                                  @RequestParam(value = "description", required = false) String description) {
        if (file.isEmpty()) {
            return Result.fail("文件为空");
        }
        String originalFilename = StringUtils.cleanPath(file.getOriginalFilename());
        String fileName = System.currentTimeMillis() + "_" + originalFilename;
        File dir = new File(uploadDir);
        if (!dir.exists()) dir.mkdirs();
        File dest = new File(dir, fileName);
        try {
            file.transferTo(dest);
            String fileUrl = accessUrlPrefix + fileName;
            Knowledge knowledge = new Knowledge();
            knowledge.setFileName(originalFilename);
            knowledge.setFileUrl(fileUrl);
            knowledge.setFileSize(file.getSize());
            String ext = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                ext = originalFilename.substring(originalFilename.lastIndexOf('.') + 1);
            }
            knowledge.setFileType(ext);
            knowledge.setUploadTime(LocalDateTime.now());
            knowledge.setDescription(description);
            int insertResult = knowledgeService.saveKnowledge(knowledge);
            if (insertResult > 0) {
                knowledgeService.processAndSaveChunks(dest, originalFilename, knowledge.getId());
                knowledgeService.parseAndSaveProductParamsIfNeeded(dest, originalFilename, knowledge.getId());
                return Result.ok(fileUrl);
            } else {
                return Result.fail("插入知识库失败");
            }
        } catch (Exception e) {
            return Result.fail("上传失败: " + e.getMessage());
        }
    }

    @GetMapping("/list")
    public Result listKnowledge() {
        List<Knowledge> files = knowledgeService.getAllKnowledge();
        return Result.ok(files);
    }

    @PostMapping("/delete")
    public Result deleteKnowledge(@RequestParam("id") Long id) {
        knowledgeService.deleteKnowledgeById(id);
        return Result.ok();
    }

    @PostMapping("/updateDesc")
    public Result updateDescription(@RequestParam("id") Long id, @RequestParam("description") String description) {
        knowledgeService.updateDescription(id, description);
        return Result.ok();
    }

    @PostMapping("/updateName")
    public Result updateFileName(@RequestParam("id") Long id, @RequestParam("fileName") String fileName) {
        knowledgeService.updateFileName(id, fileName);
        return Result.ok();
    }

    @PostMapping(value = "/knowledge-cs", produces = "text/event-stream;charset=UTF-8")
    public Flux<String> smartKnowledgeCustomerService(
            @RequestParam String message,
            @RequestParam(defaultValue = "1") String conversationId,
            @RequestParam(defaultValue = "你是知识库智能客服，请结合下方知识片段为用户提供专业、准确、有见地的问答。") String prompt,
            @RequestParam(defaultValue = "1024") Integer max_tokens,
            @RequestParam(defaultValue = "0.95") Double temperature,
            @RequestParam(defaultValue = "0.7") Double top_p,
            @RequestParam(defaultValue = "5") Integer topN
    ) {
        boolean isParamQuery = knowledgeService.isProductParamQueryAI(message);
        if (isParamQuery) {
            // 参数查询逻辑，返回文本流
            String paramPrompt = "你是一个产品参数智能助手。请从下述用户问题中提取出'产品名称'和'参数名称'，并以JSON格式返回。例如：{\"product\":\"蓝牙耳机\",\"param\":\"型号\"}。如果无法提取，返回空JSON：{}。\n用户问题：" + message;
            ChatOptions options = ChatOptions.builder()
                .maxTokens(512)
                .temperature(0.2)
                .topP(0.7)
                .build();
            String aiResult = chatClient.prompt(paramPrompt)
                .options(options)
                .user("参数意图理解")
                .stream()
                .content()
                .collect(java.util.stream.Collectors.joining())
                .block();
            java.util.Map<String, String> intent;
            try {
                intent = new com.fasterxml.jackson.databind.ObjectMapper().readValue(aiResult, java.util.Map.class);
            } catch (Exception e) {
                return Flux.just("data: AI解析失败: " + aiResult + "\n\n", "data:[DONE]\n\n");
            }
            String productName = intent.get("product");
            String paramName = intent.get("param");
            if (productName == null || paramName == null) {
                return Flux.just("data: 未能识别出产品或参数，请换种问法。\n\n", "data:[DONE]\n\n");
            }
            java.util.List<ProductParam> params = productParamService.queryByProductAndParam(productName, paramName);
            if (params.isEmpty()) {
                return Flux.just("data: 未查到相关参数。\n\n", "data:[DONE]\n\n");
            }
            StringBuilder answer = new StringBuilder();
            for (ProductParam p : params) {
                answer.append(productName).append("的").append(paramName).append("是：").append(p.getParamValue()).append("；");
            }
            return Flux.just("data: " + answer.toString() + "\n\n", "data:[DONE]\n\n");
        } else {
            // 直接复用原有流式智能客服接口
            return chatController.knowledgeCustomerServiceChat(
                message, conversationId, prompt, max_tokens, temperature, top_p, topN
            );
        }
    }

    /**
     * 多条件筛选知识库文件（POST版）
     */
    @PostMapping("/filterList")
    public Result filterKnowledgeList(@RequestBody java.util.Map<String, String> params) {
        String fileName = params.getOrDefault("fileName", null);
        String fileType = params.getOrDefault("fileType", null);
        String description = params.getOrDefault("description", null);
        String startTime = params.getOrDefault("startTime", null);
        String endTime = params.getOrDefault("endTime", null);
        java.time.LocalDateTime start = null, end = null;
        if (startTime != null && !startTime.trim().isEmpty()) {
            start = java.time.LocalDateTime.parse(startTime);
        }
        if (endTime != null && !endTime.trim().isEmpty()) {
            end = java.time.LocalDateTime.parse(endTime);
        }
        java.util.List<Knowledge> files = knowledgeService.filterKnowledge(fileName, fileType, description, start, end);
        return Result.ok(files);
    }

    /**
     * 一键删除所有知识库文件
     */
    @PostMapping("/deleteAll")
    public Result deleteAllKnowledge() {
        knowledgeService.deleteAllKnowledge();
        return Result.ok();
    }
} 