//package com.chatai.config;
//
//import com.chatai.utils.LoginInterceptor;
//import com.chatai.utils.RefreshTokenInterceptor;
//import lombok.RequiredArgsConstructor;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.data.redis.core.StringRedisTemplate;
//import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
//import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
//import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
//
//
//
///**
// * @author CYJ
// * @version 2025/02/13 12:45
// * @className MvcConfig
// * @description 拦截器配置
// **/
//@Configuration
//@RequiredArgsConstructor
//public class MvcConfig implements WebMvcConfigurer {
//
//    private final StringRedisTemplate stringRedisTemplate;
//
//    @Override
//    public void addInterceptors(InterceptorRegistry registry) {
//        registry.addInterceptor(new LoginInterceptor())
//                .excludePathPatterns(
//                        "/upload/**",
//                        "/user/code",
//                        "/user/login").order(1);
//
//        registry.addInterceptor(new RefreshTokenInterceptor(stringRedisTemplate)).order(0);
//    }
//}
