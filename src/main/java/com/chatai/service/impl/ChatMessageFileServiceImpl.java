package com.chatai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.chatai.entity.ChatMessageFile;
import com.chatai.mapper.ChatMessageFilesMapper;
import com.chatai.service.ChatMessageFileService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ChatMessageFileServiceImpl implements ChatMessageFileService {
    private final ChatMessageFilesMapper chatMessageFilesMapper;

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
} 