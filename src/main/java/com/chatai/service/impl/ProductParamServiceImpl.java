package com.chatai.service.impl;

import com.chatai.entity.ProductParam;
import com.chatai.mapper.ProductParamMapper;
import com.chatai.service.ProductParamService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;

@Service
public class ProductParamServiceImpl implements ProductParamService {
    @Autowired
    private ProductParamMapper productParamMapper;

    @Override
    public void saveBatch(List<ProductParam> params) {
        for (ProductParam param : params) {
            productParamMapper.insert(param);
        }
    }

    @Override
    public List<ProductParam> queryByProductAndParam(String productName, String paramName) {
        QueryWrapper<ProductParam> wrapper = new QueryWrapper<>();
        wrapper.like("product_name", productName).like("param_name", paramName);
        return productParamMapper.selectList(wrapper);
    }
} 