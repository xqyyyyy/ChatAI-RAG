package com.chatai.utils;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.chatai.entity.ChatMessage;
import com.chatai.mapper.ChatMessagesMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @author CYJ
 * @version 2025/05/28 17:09
 * @className MysqlChatMemory
 * @description
 **/
@Component
@RequiredArgsConstructor
public class MysqlChatMemory implements ChatMemory {

    private final ChatMessagesMapper chatMessagesMapper;


    @Override
    public void add(String conversationId, List<Message> messages) {
        List<ChatMessage> entities = messages.stream()
                .map(msg -> {
                    ChatMessage entity = new ChatMessage();
                    entity.setConversationId(conversationId);
                    entity.setContent(msg.getText());

                    if (msg instanceof UserMessage) {
                        entity.setMessageType(MessageType.USER);
                    } else if (msg instanceof AssistantMessage) {
                        entity.setMessageType(MessageType.ASSISTANT);
                    }

                    entity.setCreatedAt(LocalDateTime.now());
                    return entity;
                })
                .collect(Collectors.toList());
        chatMessagesMapper.insert(entities);
    }

    @Override
    public List<Message> get(String conversationId) {
        QueryWrapper<ChatMessage> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("conversation_id", conversationId);
        List<ChatMessage> entities = chatMessagesMapper.selectList(queryWrapper);

        return entities.stream()
                .map(entity -> {
                    switch (entity.getMessageType()) {
                        case USER:
                            return new UserMessage(entity.getContent());
                        case ASSISTANT:
                            return new AssistantMessage(entity.getContent());
                        default:
                            throw new IllegalArgumentException("未知的消息类型");
                    }
                })
                .collect(Collectors.toList());

    }

    @Override
    public void clear(String conversationId) {
        QueryWrapper<ChatMessage> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("conversation_id", conversationId);
        chatMessagesMapper.delete(queryWrapper); // 执行删除操作
    }

    public Message getLast(String conversationId) {
        QueryWrapper<ChatMessage> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("conversation_id", conversationId)
                .orderByDesc("created_at") // 按创建时间降序排序
                .last("LIMIT 1"); // 限制只返回一条记录
        ChatMessage entity = chatMessagesMapper.selectOne(queryWrapper);

        if (entity == null) {
            return null; // 如果没有找到记录，返回 null
        }

        // 根据消息类型创建对应的 Message 对象
        switch (entity.getMessageType()) {
            case USER:
                return new UserMessage(entity.getContent());
            case ASSISTANT:
                return new AssistantMessage(entity.getContent());
            default:
                throw new IllegalArgumentException("未知的消息类型");
        }
    }

}
