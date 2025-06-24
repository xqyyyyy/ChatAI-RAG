package com.chatai.service;

import com.chatai.entity.ProductParam;
import java.util.List;

public interface ProductParamService {
    void saveBatch(List<ProductParam> params);
    List<ProductParam> queryByProductAndParam(String productName, String paramName);
} 