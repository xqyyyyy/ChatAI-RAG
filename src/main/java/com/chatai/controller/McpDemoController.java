package com.chatai.controller;

import com.chatai.service.impl.McpPythonService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/mcp-demo")
public class McpDemoController {
    @Autowired
    private McpPythonService mcpPythonService;

    @GetMapping(value = "/add", produces = "text/event-stream;charset=UTF-8")
    public Flux<String> add(@RequestParam int a, @RequestParam int b) {
        return mcpPythonService.callAdd(a, b);
    }

    @GetMapping(value = "/greet", produces = "text/event-stream;charset=UTF-8")
    public Flux<String> greet(@RequestParam String name) {
        return mcpPythonService.callGreeting(name);
    }
} 