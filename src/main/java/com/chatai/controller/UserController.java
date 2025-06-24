package com.chatai.controller;

import cn.hutool.system.UserInfo;
import com.chatai.dto.LoginFormDTO;
import com.chatai.dto.UserDTO;
import com.chatai.entity.Result;
import com.chatai.service.IUserService;
import com.chatai.utils.UserHolder;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 用户接口
 * @author CYJ
 * @version 2025/05/25 22:34
 * @className UserController
 **/
@Slf4j
@RestController
@RequestMapping("/user")
public class UserController {

    @Resource
    private IUserService userService;
    /**
     * 发送验证码
     * @author CYJ
     * @date 2025/1/13 下午11:22
     * @param phone 手机号
     * @param session session
     * @return com.ExploreJoyHub.dto.Result
     */
    @PostMapping("/code")
    public Result sendCode(@RequestParam("phone") String phone, HttpSession session) {
        // 发送短信验证码并保存验证码
        return userService.sendCode(phone, session);
    }

    /**
     * 登录
     * @author CYJ
     * @date 2025/1/13 下午11:27
     * @param loginForm 包含手机号、验证码或手机号、密码
     * @param session session
     * @return com.ExploreJoyHub.dto.Result
     */
    @PostMapping("/login")
    public Result login(@RequestBody LoginFormDTO loginForm, HttpSession session) {
        // 登录
        return userService.login(loginForm, session);
    }

    /**
     * 登出
     * @author CYJ
     * @date 2025/6/3 上午11:25
     * @return com.chatai.entity.Result
     */
    @PostMapping("/logout")
    public Result logout() {
        // TODO 实现登出功能
        return Result.fail("功能未完成");
    }

    @GetMapping("/me")
    public Result me() {
        // 获取当前登录的用户并返回
        UserDTO userInfo = UserHolder.getUser();
        return Result.ok(userInfo);
    }
}
