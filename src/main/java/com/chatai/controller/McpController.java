package com.chatai.controller;

import com.chatai.entity.ProductParam;
import com.chatai.entity.Result;
import com.chatai.service.ProductParamService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/mcp")
@RequiredArgsConstructor
public class McpController {
    private final ChatClient chatClient;
    private final ProductParamService productParamService;

    @PostMapping("/ask")
    public Result askProductParam(@RequestBody Map<String, String> body) {
        String question = body.get("question");
        if (question == null || question.trim().isEmpty()) {
            return Result.fail("问题不能为空");
        }
        // 1. 用AI理解意图
        String prompt = "你是一个产品参数智能助手。请从下述用户问题中提取出'产品名称'和'参数名称'，并以JSON格式返回。例如：{\"product\":\"蓝牙耳机\",\"param\":\"型号\"}。如果无法提取，返回空JSON：{}。\n用户问题：" + question;
        ChatOptions options = ChatOptions.builder()
            .maxTokens(512)
            .temperature(0.2)
            .topP(0.7)
            .build();
        String aiResult = chatClient.prompt(prompt)
                .options(options)
                .user("参数意图理解")
                .stream()
                .content()
                .collect(Collectors.joining())
                .block();
        // 2. 解析AI返回的JSON
        Map<String, String> intent;
        try {
            intent = new ObjectMapper().readValue(aiResult, Map.class);
        } catch (Exception e) {
            return Result.fail("AI解析失败: " + aiResult);
        }
        String product = intent.get("product");
        String param = intent.get("param");
        if (product == null || param == null) {
            return Result.fail("未能识别出产品或参数，请换种问法。");
        }
        // 3. 查询参数表
        List<ProductParam> params = productParamService.queryByProductAndParam(product, param);
        if (params.isEmpty()) {
            return Result.fail("未查到相关参数。");
        }
        // 4. 组装友好答案
        StringBuilder answer = new StringBuilder();
        for (ProductParam p : params) {
            answer.append(product).append("的").append(param).append("是：").append(p.getParamValue()).append("；");
        }
        return Result.ok(answer.toString());
    }
} 