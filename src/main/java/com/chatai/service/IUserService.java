package com.chatai.service;


import com.baomidou.mybatisplus.extension.service.IService;
import com.chatai.dto.LoginFormDTO;
import com.chatai.entity.Result;
import com.chatai.entity.User;
import jakarta.servlet.http.HttpSession;

public interface IUserService extends IService<User> {
    /**
     * 发送验证码
     * @author CYJ
     * @date 2025/5/26 上午9:03
     * @description TODO
     * @param phone
     * @param session
     * @return Result
     */
    Result sendCode(String phone, HttpSession session);

    /**
     * 登录
     * @author CYJ
     * @date 2025/5/26 上午9:03
     * @description TODO
     * @param loginForm
     * @param session
     * @return Result
     */
    Result login(LoginFormDTO loginForm, HttpSession session);
}
