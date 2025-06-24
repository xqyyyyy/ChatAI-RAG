package com.chatai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chatai.entity.ChatMessageFile;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface ChatMessageFilesMapper extends BaseMapper<ChatMessageFile> {
    // 不需要自定义insert/select/delete方法
} 