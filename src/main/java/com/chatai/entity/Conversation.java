package com.chatai.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class Conversation {
    private String id;           // 对话ID
    private String title;        // 对话标题
    private String agentType;    // 代理类型
    private LocalDateTime createdAt;   // 创建时间
    private LocalDateTime updatedAt;   // 更新时间
} 