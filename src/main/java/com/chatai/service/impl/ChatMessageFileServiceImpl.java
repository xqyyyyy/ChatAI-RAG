package com.chatai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.chatai.entity.ChatMessageFile;
import com.chatai.mapper.ChatMessageFilesMapper;
import com.chatai.mapper.ChatMessagesMapper;
import com.chatai.service.ChatMessageFileService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
public class ChatMessageFileServiceImpl implements ChatMessageFileService {
    private final ChatMessageFilesMapper chatMessageFilesMapper;
    @Autowired
    private ChatMessagesMapper chatMessagesMapper;

    public ChatMessageFileServiceImpl(ChatMessageFilesMapper chatMessageFilesMapper) {
        this.chatMessageFilesMapper = chatMessageFilesMapper;
    }

    @Override
    public void saveFile(ChatMessageFile file) {
        chatMessageFilesMapper.insert(file);
    }

    @Override
    public List<ChatMessageFile> getFilesByConversationId(String conversationId) {
        QueryWrapper<ChatMessageFile> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("conversation_id", conversationId);
        return chatMessageFilesMapper.selectList(queryWrapper);
    }

    @Override
    public void deleteFilesByConversationId(String conversationId) {
        QueryWrapper<ChatMessageFile> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("conversation_id", conversationId);
        chatMessageFilesMapper.delete(queryWrapper);
    }

    @Override
    public List<ChatMessageFile> getFilesByMessageIds(List<Long> messageIds) {
        if (messageIds == null || messageIds.isEmpty()) return java.util.Collections.emptyList();
        QueryWrapper<ChatMessageFile> queryWrapper = new QueryWrapper<>();
        queryWrapper.in("chat_message_id", messageIds);
        return chatMessageFilesMapper.selectList(queryWrapper);
    }

    @Override
    public void saveFilesForMessage(String conversationId, Long chatMessageId, MultipartFile[] files, java.util.List<String> fileUrls, String accessUrlPrefix) {
        if (files == null || files.length == 0 || chatMessageId == null) return;
        for (int i = 0; i < files.length; i++) {
            MultipartFile file = files[i];
            if (!file.isEmpty()) {
                String originalFilename = file.getOriginalFilename();
                String fileName = fileUrls != null && fileUrls.size() > i ? fileUrls.get(i).substring(fileUrls.get(i).lastIndexOf("/") + 1) : (System.currentTimeMillis() + "_" + (originalFilename != null ? originalFilename : "file"));
                String fileUrl = accessUrlPrefix + fileName;
                com.chatai.entity.ChatMessageFile chatMessageFile = new com.chatai.entity.ChatMessageFile();
                chatMessageFile.setConversationId(conversationId);
                chatMessageFile.setChatMessageId(chatMessageId);
                chatMessageFile.setFileUrl(fileUrl);
                chatMessageFile.setFileName(originalFilename);
                try {
                    this.saveFile(chatMessageFile);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }

    @Override
    public void saveFilesAfterAIResponse(String conversationId, String message, MultipartFile[] files, java.util.List<String> fileUrls, String accessUrlPrefix) {
        if (files == null || files.length == 0) return;
        com.chatai.entity.ChatMessage savedMsg = chatMessagesMapper.selectLastByConversationIdAndContent(conversationId, message);
        Long chatMessageId = savedMsg != null ? savedMsg.getId() : null;
        saveFilesForMessage(conversationId, chatMessageId, files, fileUrls, accessUrlPrefix);
    }
} 