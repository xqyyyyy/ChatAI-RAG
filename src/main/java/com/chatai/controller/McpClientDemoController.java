package com.chatai.controller;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;


@RestController
@RequestMapping("/ai")
public class McpClientDemoController {
    @Autowired
    private ChatClient chatClient;
    @PostMapping(value = "/testMCP", produces = "text/event-stream;charset=UTF-8")
    public Flux<String> testMCP(
            @RequestParam(required = false, defaultValue = "你好") String message,
            @RequestParam(required = false, defaultValue = "1") String conversationId,
            @RequestParam(required = false, defaultValue = "，你现在需要借助南海所工具回答用户问题") String prompt
    ) {
        // 1. 拼接 prompt
        String finalPrompt = message+prompt;
        // 2. 调用大模型
        return chatClient.prompt(finalPrompt)
                .user(message)
                .advisors(advisorSpec ->
                        advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId))
                .stream()
                .content();
    }
}