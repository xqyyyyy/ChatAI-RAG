package com.chatai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chatai.entity.ChatMessage;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author CYJ
 * @version 2025/05/28 16:50
 * @className chatMessagesMapper
 * @description
 **/
public interface ChatMessagesMapper extends BaseMapper<ChatMessage> {
    @Select("SELECT DISTINCT conversation_id FROM chat_messages order by created_at desc")
    List<String> getAllConversationIds();

    // 新增：根据conversationId、content、createdAt查找消息
    @Select("SELECT * FROM chat_messages WHERE conversation_id = #{conversationId} AND content = #{content} AND created_at = #{createdAt} LIMIT 1")
    ChatMessage selectByConversationIdContentAndCreatedAt(@Param("conversationId") String conversationId, @Param("content") String content, @Param("createdAt") java.time.LocalDateTime createdAt);

    @Select("SELECT * FROM chat_messages WHERE conversation_id = #{conversationId} AND content = #{content} ORDER BY created_at DESC LIMIT 1")
    ChatMessage selectLastByConversationIdAndContent(@Param("conversationId") String conversationId, @Param("content") String content);

    @Select("SELECT agent_type FROM conversation WHERE id = #{conversationId} LIMIT 1")
    String getAgentTypeById(@Param("conversationId") String conversationId);
}
