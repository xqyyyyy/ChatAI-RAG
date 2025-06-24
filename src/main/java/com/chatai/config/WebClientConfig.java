package com.chatai.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {
    @Bean
    public WebClient webClient() {
        return WebClient.builder().build();
    }

    @Bean
    public WebClient mcpWebClient() {
        return WebClient.builder()
                .baseUrl("http://localhost:8000/mcp") // 如有需要请改为你的 fastmcp 地址
                .defaultHeader("Accept", "text/event-stream")
                .build();
    }
} 