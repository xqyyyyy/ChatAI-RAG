package com.chatai.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

@Service
public class McpPythonService {
    @Autowired
    private WebClient webClient;

    public Flux<String> callAdd(int a, int b) {
        String url = "http://127.0.0.1:8000/tools/add";
        String body = String.format("{\"a\": %d, \"b\": %d}", a, b);
        return webClient.post()
                .uri(url)
                .header("Accept", "text/event-stream")
                .header("Content-Type", "application/json")
                .bodyValue(body)
                .retrieve()
                .bodyToFlux(String.class);
    }

    public Flux<String> callGreeting(String name) {
        String url = "http://127.0.0.1:8000/resources/greeting://" + name;
        return webClient.get()
                .uri(url)
                .header("Accept", "text/event-stream")
                .retrieve()
                .bodyToFlux(String.class);
    }
} 