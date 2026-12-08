package com.jumai.ticket.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.stp.StpUtil;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class SaTokenConfig implements WebMvcConfigurer {
    public static final String BOOT_ID = java.util.UUID.randomUUID().toString();

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 注册 Sa-Token 拦截器，校验规则为 StpUtil.checkLogin()
        registry.addInterceptor(new SaInterceptor(handle -> {
                    StpUtil.checkLogin();
                    Object bootIdInSession = StpUtil.getTokenSession().get("bootId");
                    if (bootIdInSession == null || !BOOT_ID.equals(String.valueOf(bootIdInSession))) {
                        StpUtil.logout();
                        StpUtil.checkLogin();
                    }
                }))
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/user/login",
                        "/api/user/register",
                        "/api/user/reset-password",
                        "/api/system/init-db",
                        "/api/ticket/list",
                        "/api/ticket/categories",
                        "/api/ticket/detail/**",
                        "/api/ticket/comments/**",
                        "/api/support/ticket-image",
                        "/api/verify-code/send",
                        "/api/verify-code/view",
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html"
                );
    }
}
