package com.chatai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chatai.entity.ChatMessage;
import com.chatai.entity.IdAgent;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * @author CYJ
 * @version 2025/06/09 17:02
 * @className IdAgentMapper
 * @description mapper接口
 **/
public interface IdAgentMapper extends BaseMapper<IdAgent> {
    @Select("SELECT agent_type from id_agent where id = #{conversationId}")
    String getAgentTypeById(String conversationId);

    @Delete("DELETE from id_agent where id = #{conversationId}")
    void deleteAgentTypeById(String conversationId);
}
