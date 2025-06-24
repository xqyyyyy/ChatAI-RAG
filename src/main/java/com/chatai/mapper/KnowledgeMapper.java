package com.chatai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chatai.entity.Knowledge;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface KnowledgeMapper extends BaseMapper<Knowledge> {
    // 无需自定义方法，BaseMapper 已有常用 CRUD
} 