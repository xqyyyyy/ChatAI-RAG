package com.chatai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chatai.entity.ProductParam;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ProductParamMapper extends BaseMapper<ProductParam> {
    // 新增字段：productId, productName 用于产品参数归属
} 