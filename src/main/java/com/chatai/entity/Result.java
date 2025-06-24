package com.chatai.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * @author CYJ
 * @version 2025/05/24 20:32
 * @className Result
 * @description 统一返回响应
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Result {
    /**
     * 是否成功
     */
    private Boolean success;

    /**
     * 错误信息，当success为false时提供详细错误描述
     */
    private String errorMsg;

    /**
     * 返回的数据内容
     */
    private Object data;

    /**
     * 数据总数，通常用于分页查询时返回总记录数
     */
    private Long total;

    /**
     * 成功响应的构造方法，无返回数据
     * @return 成功响应对象
     */
    public static Result ok() {
        return new Result(true, null, null, null);
    }

    /**
     * 成功响应的构造方法，包含返回数据
     * @param data 返回的数据内容
     * @return 成功响应对象
     */
    public static Result ok(Object data) {
        return new Result(true, null, data, null);
    }

    /**
     * 成功响应的构造方法，包含返回数据和总记录数
     * @param data 返回的数据内容
     * @param total 数据总数
     * @return 成功响应对象
     */
    public static Result ok(List<?> data, Long total) {
        return new Result(true, null, data, total);
    }

    /**
     * 失败响应的构造方法
     * @param errorMsg 错误信息
     * @return 失败响应对象
     */
    public static Result fail(String errorMsg) {
        return new Result(false, errorMsg, null, null);
    }
}