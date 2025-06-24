package com.chatai.service;

import com.chatai.entity.ChatMessageFile;
import java.util.List;

public interface ChatMessageFileService {
    void saveFile(ChatMessageFile file);
    List<ChatMessageFile> getFilesByConversationId(String conversationId);
    void deleteFilesByConversationId(String conversationId);
    List<ChatMessageFile> getFilesByMessageIds(List<Long> messageIds);
} 