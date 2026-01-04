package com.chatai.service;

import com.chatai.entity.ChatMessageFile;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public interface ChatMessageFileService {
    void saveFile(ChatMessageFile file);
    List<ChatMessageFile> getFilesByConversationId(String conversationId);
    void deleteFilesByConversationId(String conversationId);
    List<ChatMessageFile> getFilesByMessageIds(List<Long> messageIds);
    void saveFilesForMessage(String conversationId, Long chatMessageId, MultipartFile[] files, List<String> fileUrls, String accessUrlPrefix);
    void saveFilesAfterAIResponse(String conversationId, String message, MultipartFile[] files, java.util.List<String> fileUrls, String accessUrlPrefix);
} 