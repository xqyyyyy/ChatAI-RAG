package com.chatai.controller;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.ai.chat.prompt.ChatOptions;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/ai")
public class McpClientDemoController {
    @Autowired
    private ChatClient chatClient;

    @GetMapping("/testMCP")
    public Flux<String> generate(@RequestParam(value = "message", defaultValue = "  请用工具推荐南海所研究方向") String message) {
        return chatClient.prompt(message).stream().content();
    }
}