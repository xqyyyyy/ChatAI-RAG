package com.chatai.entity;

/**
 * @author CYJ
 * @version 2025/05/25 22:24
 * @className ChatMessage
 * @description 聊天消息
 */
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import org.springframework.ai.chat.messages.MessageType;

import java.time.LocalDateTime;
@TableName("chat_messages")
@Data
public class ChatMessage {
    /**
     * 消息唯一标识
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 对话标识，用于区分不同的对话
     */
    private String conversationId;

    /**
     * 消息类型
     */
    private MessageType messageType;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 消息创建时间
     */
    private LocalDateTime createdAt;


}