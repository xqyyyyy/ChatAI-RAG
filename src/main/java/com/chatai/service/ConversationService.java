package com.chatai.service;

import com.chatai.entity.Conversation;
import java.util.List;

public interface ConversationService {
    String createConversation(String title, String agentType);
    Conversation getConversationById(String id);
    List<Conversation> getAllConversations();
    void deleteConversationById(String id);
    void updateConversationTitle(String id, String title);
} 