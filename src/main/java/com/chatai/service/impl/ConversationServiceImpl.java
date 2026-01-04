package com.chatai.service.impl;

import com.chatai.entity.Conversation;
import com.chatai.mapper.ConversationMapper;
import com.chatai.service.ConversationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class ConversationServiceImpl implements ConversationService {
    @Autowired
    private ConversationMapper conversationMapper;

    @Override
    public String createConversation(String title, String agentType) {
        Conversation conv = new Conversation();
        conv.setId(UUID.randomUUID().toString());
        conv.setTitle(title);
        conv.setAgentType(agentType);
        conv.setCreatedAt(LocalDateTime.now());
        conv.setUpdatedAt(LocalDateTime.now());
        conversationMapper.insert(conv);
        return conv.getId();
    }

    @Override
    public Conversation getConversationById(String id) {
        return conversationMapper.selectById(id);
    }

    @Override
    public List<Conversation> getAllConversations() {
        return conversationMapper.selectList(null);
    }

    @Override
    public void deleteConversationById(String id) {
        conversationMapper.deleteById(id);
    }

    @Override
    public void updateConversationTitle(String id, String title) {
        Conversation conv = conversationMapper.selectById(id);
        if (conv != null) {
            conv.setTitle(title);
            conv.setUpdatedAt(LocalDateTime.now());
            conversationMapper.updateById(conv);
        }
    }
} 