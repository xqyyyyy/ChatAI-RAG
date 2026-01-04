package com.chatai.config;

import com.chatai.utils.MysqlChatMemory;
import org.springframework.ai.chat.client.ChatClient;

import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;

import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @author CYJ
 * @version 2025/05/22 21:08
 * @className CommonConfiguration
 * @description
 **/
@Configuration
public class CommonConfiguration {

//    MessageWindowChatMemory memory = MessageWindowChatMemory.builder()
//            .maxMessages(10)
//            .build();
    @Autowired
    private MysqlChatMemory mysqlChatMemory;
    @Bean
    public ChatClient chatClient(OpenAiChatModel model, ToolCallbackProvider toolCallbackProvider) {
        return ChatClient
                .builder(model)
                .defaultSystem("你的名字是名字叫问鲤AI助手，是一个乐于解答各种问题的助手，，你的任务是为用户提供专业、准确、有见地的建议。")
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(mysqlChatMemory).build())
                .defaultToolCallbacks(toolCallbackProvider)
                .build();
    }

    @Bean
    public ChatClient titleChatClient(OpenAiChatModel model, ToolCallbackProvider toolCallbackProvider) {
        return ChatClient
                .builder(model)
                .defaultSystem("你的名字是名字叫问鲤AI助手，是一个乐于解答各种问题的助手，，你的任务是为用户提供专业、准确、有见地的建议。")
                .defaultToolCallbacks(toolCallbackProvider)
                .build();
    }
}
