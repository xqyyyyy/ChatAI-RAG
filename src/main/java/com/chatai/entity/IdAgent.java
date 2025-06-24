package com.chatai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @author CYJ
 * @version 2025/06/09 16:59
 * @className IdAgent
 * @description id和agent之间的映射
 **/
@TableName("id_agent")
@Data
@AllArgsConstructor
public class IdAgent {
    private String id;

    public enum agentType{
        custom, spelling, rednote, knowledge
    }
    private agentType agentType;

    /**
     * 消息创建时间
     */
    private LocalDateTime createdAt;
}
