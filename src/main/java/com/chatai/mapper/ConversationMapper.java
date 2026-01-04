package com.chatai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chatai.entity.Conversation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ConversationMapper extends BaseMapper<Conversation> {
    // 可根据需要添加自定义SQL方法
    @Update("UPDATE conversation SET title = #{title}, updated_at = NOW() WHERE id = #{id}")
    int updateConversationTitle(@Param("id") String id, @Param("title") String title);
} 