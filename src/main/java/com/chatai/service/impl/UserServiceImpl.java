package com.chatai.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import cn.hutool.core.lang.UUID;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.chatai.dto.LoginFormDTO;
import com.chatai.dto.UserDTO;
import com.chatai.entity.Result;
import com.chatai.entity.User;
import com.chatai.mapper.UserMapper;
import com.chatai.service.IUserService;
import com.chatai.utils.RedisConstants;
import com.chatai.utils.RegexUtils;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;



import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static com.chatai.utils.SystemConstants.USER_NICK_NAME_PREFIX;


@Slf4j
@Service

public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements IUserService {
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Qualifier("redisTemplate")
    @Autowired
    private RedisTemplate redisTemplate;

    /**
     * 发送验证码
     * @author CYJ
     * @date 2025/1/13 下午11:46
     * @param phone 手机号
     * @param session session
     * @return com.ExploreJoyHub.dto.Result
     */
    @Override
    public Result sendCode(String phone, HttpSession session) {
        // 校验手机号
        if (RegexUtils.isPhoneInvalid(phone)) {
            // 无效手机号
            return Result.fail("手机号格式错误！");
        }
        // 手机号符合格式
        String code = RandomUtil.randomNumbers(6);

        //保存验证码到redis
        //key为手机号，值为验证码
        stringRedisTemplate.opsForValue().set(RedisConstants.LOGIN_CODE_KEY + phone,code, RedisConstants.LOGIN_CODE_TTL, TimeUnit.MINUTES);

        // 发送验证码
        //TODO 需引入第三方平台发送验证码
        log.info("发送验证码成功，验证码:{}", code);

        return Result.ok();
    }

    /**
     * 登录
     * @author CYJ
     * @date 2025/1/13 下午11:27
     * @param loginForm 包含手机号、验证码或手机号、密码
     * @param session session
     * @return com.ExploreJoyHub.dto.Result
     */
    @Override
    public Result login(LoginFormDTO loginForm, HttpSession session) {
        // 校验手机号
        if (RegexUtils.isPhoneInvalid(loginForm.getPhone())) {
            // 无效手机号
            return Result.fail("手机号格式错误！");
        }
        //校验验证码
        String code = stringRedisTemplate.opsForValue().get(RedisConstants.LOGIN_CODE_KEY + loginForm.getPhone());
        String userCode = loginForm.getCode();
        if(code == null || !code.equals(userCode)) {
            // 验证码错误
            return Result.fail("验证码错误！");
        }
        // 验证码正确
        User user = query().eq("phone", loginForm.getPhone()).one();
        if(user == null) {
            // 用户不存在
            user = createUserWithPhone(loginForm.getPhone());
        }
        UserDTO userDTO = new UserDTO();

        //随机生成token
        String token = UUID.randomUUID().toString(true);

        BeanUtils.copyProperties(user, userDTO);
        Map<String, Object> userMap = BeanUtil.beanToMap(userDTO, new HashMap<>(),
                CopyOptions.create()
                        .setIgnoreNullValue(true)
                        .setFieldValueEditor((fieldName, fieldValue) -> fieldValue == null ? null : fieldValue.toString()));
        stringRedisTemplate.opsForHash().putAll(RedisConstants.LOGIN_USER_KEY +token,userMap);
        //设置有效期
        stringRedisTemplate.expire(RedisConstants.LOGIN_USER_KEY +token,RedisConstants.LOGIN_USER_TTL, TimeUnit.SECONDS);

        return Result.ok(token);
    }

    /**
     * 根据手机号创建用户
     * @author CYJ
     * @date 2025/2/12 下午7:31
     * @description TODO
     * @param phone
     * @return com.ExploreJoyHub.entity.User
     */
    private User createUserWithPhone(String phone) {
        // 创建用户
        User user = new User();
        user.setPhone(phone);
        user.setNickName(USER_NICK_NAME_PREFIX + RandomUtil.randomNumbers(10));
        // 保存用户到数据库
        save(user);
        return user;
    }
}
