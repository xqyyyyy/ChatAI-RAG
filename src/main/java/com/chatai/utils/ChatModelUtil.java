package com.chatai.utils;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.prompt.ChatOptions;
import reactor.core.publisher.Flux;

public class ChatModelUtil {
    public static Flux<String> streamChat(
            ChatClient chatClient,
            String prompt,
            String userMessage,
            String conversationId,
            ChatOptions options,
            String dataEventTemplate,
            String endMarker
    ) {
        return chatClient.prompt(prompt)
                .options(options)
                .user(userMessage)
                .advisors(advisorSpec ->
                        advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId))
                .stream()
                .content()
                .map(content -> String.format(dataEventTemplate, content))
                .concatWith(Flux.just(endMarker));
    }
}
