package com.chatai.dto;

import lombok.Data;

/**
 * @author CYJ
 * @version 2025/06/03 09:13
 * @className LoginFormDTO
 * @description 登录DTO
 **/
@Data
public class LoginFormDTO {
    /**
     * 手机号
     */
    private String phone;

    /**
     * 验证码
     */
    private String code;

    /**
     * 密码
     */
    private String password;
}