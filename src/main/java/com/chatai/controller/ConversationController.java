package com.chatai.controller;

import com.chatai.entity.ChatMessageFile;
import com.chatai.entity.Conversation;
import com.chatai.mapper.ConversationMapper;
import com.chatai.entity.Result;
import com.chatai.mapper.ChatMessagesMapper;
import com.chatai.service.ChatMessageFileService;
import com.chatai.utils.MysqlChatMemory;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import com.chatai.entity.ChatMessage;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import java.util.stream.Collectors;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

@RestController
@RequestMapping("/conversation")
@RequiredArgsConstructor
public class ConversationController {
    private final ChatMessageFileService chatMessageFileService;
    @Autowired
    private ConversationMapper conversationMapper;
    @Autowired
    private ChatMessagesMapper chatMessagesMapper;
    private final ChatClient chatClient;
    @Autowired
    private ChatClient titleChatClient;

    private final MysqlChatMemory mysqlChatMemory;

    @PostMapping("/create")
    public Result createConversation(@RequestBody java.util.Map<String, String> params) {
        String title = params.get("title");
        String agentType = params.get("agentType");
        Conversation conv = new Conversation();
        conv.setId(java.util.UUID.randomUUID().toString());
        conv.setTitle(title);
        conv.setAgentType(agentType);
        conv.setCreatedAt(java.time.LocalDateTime.now());
        conv.setUpdatedAt(java.time.LocalDateTime.now());
        conversationMapper.insert(conv);
        return Result.ok(conv.getId());
    }

    /**
     * 获取所有对话（不统计消息数量）
     */
    @GetMapping("/list")
    public Result listConversations() {
        // 1. 查询所有对话ID
        List<String> conversationIds = chatMessagesMapper.getAllConversationIds();
        List<Map<String, Object>> result = new java.util.ArrayList<>();
        for (String convId : conversationIds) {
            Conversation conv = conversationMapper.selectById(convId);
            if (conv == null) continue;
            // 查找该对话最后一条消息
            ChatMessage lastMsg = chatMessagesMapper.selectOne(
                new QueryWrapper<ChatMessage>().eq("conversation_id", convId).orderByDesc("created_at").last("limit 1")
            );
            Map<String, Object> map = new HashMap<>();
            map.put("id", conv.getId());
            map.put("title", conv.getTitle());
            map.put("agentType", conv.getAgentType());
            map.put("createdAt", conv.getCreatedAt());
            map.put("updatedAt", lastMsg != null ? lastMsg.getCreatedAt() : conv.getCreatedAt());
            result.add(map);
        }
        // 按 updatedAt 降序排序
        result.sort((a, b) -> {
            java.time.LocalDateTime t1 = (java.time.LocalDateTime)a.get("updatedAt");
            java.time.LocalDateTime t2 = (java.time.LocalDateTime)b.get("updatedAt");
            return t2.compareTo(t1);
        });
        return Result.ok(result);
    }
    /**
     * 获取对应id对话记录
     * @param conversationId
     * @return
     */
    @GetMapping("/getConversation")
    public Result returnConversation(@RequestParam(defaultValue = "1",required = false) String conversationId) {
        if (conversationId == null || conversationId.isEmpty()) {
            return Result.fail("未找到会话记录");
        }
        // 1. 查所有消息
        List<ChatMessage> messages = chatMessagesMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ChatMessage>().eq("conversation_id", conversationId)
        );
        if (messages.isEmpty()) {
            return Result.ok(java.util.Collections.emptyList());
        }
        // 2. 查所有消息id
        List<Long> messageIds = messages.stream().map(ChatMessage::getId).collect(java.util.stream.Collectors.toList());
        // 3. 查所有文件
        List<ChatMessageFile> files = chatMessageFileService.getFilesByMessageIds(messageIds);
        // 4. 按消息id分组
        java.util.Map<Long, java.util.List<ChatMessageFile>> fileMap = files.stream()
                .collect(java.util.stream.Collectors.groupingBy(ChatMessageFile::getChatMessageId));
        // 5. 组装返回
        java.util.List<java.util.Map<String, Object>> result = new java.util.ArrayList<>();
        for (ChatMessage msg : messages) {
            java.util.Map<String, Object> item = new java.util.HashMap<>();
            item.put("id", msg.getId());
            item.put("type", msg.getMessageType());
            item.put("content", msg.getContent());
            item.put("time", msg.getCreatedAt());
            // 只返回文件名和url
            java.util.List<java.util.Map<String, Object>> fileList = new java.util.ArrayList<>();
            if (fileMap.containsKey(msg.getId())) {
                for (ChatMessageFile f : fileMap.get(msg.getId())) {
                    java.util.Map<String, Object> fitem = new java.util.HashMap<>();
                    fitem.put("fileName", f.getFileName());
                    fitem.put("fileUrl", f.getFileUrl());
                    fileList.add(fitem);
                }
            }
            item.put("files", fileList);
            result.add(item);
        }
        return Result.ok(result);
    }
    @PostMapping("/generateTitle")
    public Result generateTitle(@RequestBody Map<String, String> params) {
        String conversationId = params.get("conversationId");
        // 查前两条消息
        List<ChatMessage> msgs = chatMessagesMapper.selectList(
            new QueryWrapper<ChatMessage>().eq("conversation_id", conversationId).orderByAsc("created_at").last("limit 2")
        );
        if (msgs.size() < 2) {
            return Result.fail("消息不足两条，无法生成标题");
        }
        String userMsg = msgs.get(0).getContent();
        String titlePrompt = "帮我为下述用户问题生成一个用于文档侧边目录的简洁标题，风格要实用、专业、直白，不要广告语，不要文学化。每条标题控制在10字以内，参考风格如：“Docker运行问题”“南海所接口示例”“Word段落向量化存储”。用户问题是：" + userMsg;
        ChatOptions titleOptions = ChatOptions.builder().maxTokens(16).temperature(0.3).topP(0.7).build();
        String aiTitle = titleChatClient.prompt(titlePrompt)
            .options(titleOptions)
            .user("标题生成")
            .stream()
            .content()
            .collect(Collectors.joining())
            .block();
        if (aiTitle != null && !aiTitle.trim().isEmpty()) {
            aiTitle = aiTitle.trim().replaceAll("[\r\n]+", "").replaceAll("[\u3000\s]+", "");
            if (aiTitle.length() > 16) aiTitle = aiTitle.substring(0, 16);
            conversationMapper.updateConversationTitle(conversationId, aiTitle);
            System.out.println("标题已生成："+aiTitle);
            return Result.ok(aiTitle);
        }
        return Result.fail("AI未生成标题");
    }

    /**
     * 一键清空所有对话及消息
     */
    @DeleteMapping("/clearAll")
    public Result clearAllConversations() {
        conversationMapper.delete(null); // 删除所有会话
        return Result.ok("所有对话和消息已清空");
    }

    @DeleteMapping("/delete")
    public Result deleteConversation(@RequestParam String conversationId) {
        if (conversationId == null || conversationId.isEmpty()) {
            return Result.fail("参数错误");
        }
        int rows = conversationMapper.delete(new QueryWrapper<Conversation>().eq("id", conversationId));
        if (rows > 0) {
            return Result.ok("会话已删除");
        } else {
            return Result.fail("未找到该会话");
        }
    }

    /**
     * 更新对话标题
     */
    @PostMapping("/rename")
    public Result renameConversation(@RequestBody Map<String, String> params) {
        String conversationId = params.get("conversationId");
        String title = params.get("title");
        if (conversationId == null || conversationId.isEmpty() || title == null || title.isEmpty()) {
            return Result.fail("参数错误");
        }
        int rows = conversationMapper.updateConversationTitle(conversationId, title);
        if (rows > 0) {
            return Result.ok("标题已更新");
        } else {
            return Result.fail("未找到该会话");
        }
    }
} 