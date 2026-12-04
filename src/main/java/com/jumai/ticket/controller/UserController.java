package com.jumai.ticket.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.jumai.ticket.config.SaTokenConfig;
import com.jumai.ticket.entity.User;
import com.jumai.ticket.entity.VerifyCode;
import com.jumai.ticket.mapper.VerifyCodeMapper;
import com.jumai.ticket.mapper.UserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Tag(name = "用户管理", description = "包含 API1, API2, API3, SQL注入, 日志泄露等漏洞")
@RestController
@RequestMapping("/api/user")
@Slf4j
public class UserController {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private VerifyCodeMapper verifyCodeMapper;

    @Operation(summary = "用户登录 (API2: 身份认证失效, 日志泄露)")
    @PostMapping("/login")
    public String login(@RequestBody Map<String, String> loginReq) {
        String username = loginReq.get("username"); // 账号或手机号
        String password = loginReq.get("password");
        String code = loginReq.get("code");
        String type = loginReq.get("type"); // password 或 sms

        log.info("用户登录请求: {}", loginReq);

        if ("sms".equals(type)) {
            // 手机号 + 验证码登录
            VerifyCode latestCode = verifyCodeMapper.findLatestByPhone(username);
            if (latestCode != null && latestCode.getCode().equals(code)) {
                // 检查验证码是否在1分钟内有效
                if (latestCode.getCreateTime().plusMinutes(1).isAfter(LocalDateTime.now())) {
                    User user = userMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<User>().eq("phone", username));
                    if (user != null) {
                        StpUtil.login(user.getId());
                        StpUtil.getTokenSession().set("bootId", SaTokenConfig.BOOT_ID);
                        return "登录成功，Token: " + StpUtil.getTokenValue();
                    }
                    return "手机号未注册";
                } else {
                    return "验证码已过期";
                }
            }
            return "验证码错误或不存在";
        } else {
            // 账号 + 密码登录
            User user = userMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<User>().eq("username", username));
            if (user != null && user.getPassword().equals(password)) {
                StpUtil.login(user.getId());
                StpUtil.getTokenSession().set("bootId", SaTokenConfig.BOOT_ID);
                return "登录成功，Token: " + StpUtil.getTokenValue();
            }
            return "用户名或密码错误";
        }
    }

    @Operation(summary = "用户注册 (含验证码校验)")
    @PostMapping("/register")
    public String register(@RequestBody Map<String, String> regReq) {
        String username = regReq.get("username");
        String password = regReq.get("password");
        String phone = regReq.get("phone");
        String code = regReq.get("code");

        // 校验验证码
        VerifyCode latestCode = verifyCodeMapper.findLatestByPhone(phone);
        if (latestCode == null || !latestCode.getCode().equals(code)) {
            return "验证码错误";
        }
        // 检查验证码是否在1分钟内有效
        if (!latestCode.getCreateTime().plusMinutes(1).isAfter(LocalDateTime.now())) {
            return "验证码已过期";
        }

        // 校验用户名是否已存在
        if (userMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<User>().eq("username", username)) != null) {
            return "用户名已存在";
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(password);
        user.setPhone(phone);
        user.setRole("user");
        user.setBalance(new java.math.BigDecimal("1000.00")); // 注册送1000余额
        userMapper.insert(user);
        return "注册成功";
    }

    @Operation(summary = "获取当前登录用户信息")
    @GetMapping("/me")
    public User getMyInfo() {
        return userMapper.selectById(StpUtil.getLoginIdAsLong());
    }

    @Operation(summary = "获取所有用户列表 (管理员用)")
    @GetMapping("/list")
    public Map<String, Object> listAllUsers(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size) {
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<User> userPage = new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size);
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<User> result = userMapper.selectPage(userPage, null);
        Map<String, Object> response = new java.util.HashMap<>();
        response.put("records", result.getRecords());
        response.put("total", result.getTotal());
        response.put("pages", result.getPages());
        response.put("current", result.getCurrent());
        response.put("size", result.getSize());
        return response;
    }

    @Operation(summary = "更新用户信息 (管理员用)")
    @PostMapping("/update")
    public String updateUser(@RequestBody User user) {
        userMapper.updateById(user);
        return "用户信息更新成功";
    }

    @Operation(summary = "删除用户 (管理员用)")
    @DeleteMapping("/delete/{userId}")
    public String deleteUser(@PathVariable Long userId) {
        userMapper.deleteById(userId);
        return "用户删除成功";
    }

    @Operation(summary = "查看用户信息 (API1: BOLA)")
    @GetMapping("/{userId}")
    public User getUserInfo(@PathVariable Long userId) {
        // 漏洞演示: API没有检查用户是否有权访问特定的数据对象 (API1:2023)
        // 应该校验 StpUtil.getLoginIdAsLong() == userId
        return userMapper.selectById(userId);
    }

    @Operation(summary = "修改用户信息 (API3: 对象属性级授权失效 - Mass Assignment)")
    @PutMapping("/profile")
    public String updateProfile(@RequestBody User user) {
        // 漏洞演示: 修改用户信息，本该只允许修改用户名、手机号等，
        // 但是通过构造字段，可以修改账户余额和账户角色 (Mass Assignment)
        Long currentUserId = StpUtil.getLoginIdAsLong();
        user.setId(currentUserId);
        userMapper.updateById(user);
        return "个人资料更新成功";
    }

    @Operation(summary = "搜索用户 (SQL注入漏洞)")
    @GetMapping("/search")
    public List<User> searchUsers(@RequestParam String username) {
        String keyword = username == null ? "" : username.trim();
        if (keyword.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return userMapper.findByUsernameVulnerable(keyword);
    }

    @Operation(summary = "用户登出")
    @PostMapping("/logout")
    public String logout() {
        StpUtil.logout();
        return "已退出登录";
    }

    @Operation(summary = "找回密码 - 通过手机验证码重置密码")
    @PostMapping("/reset-password")
    public String resetPassword(@RequestBody Map<String, String> resetReq) {
        String phone = resetReq.get("phone");
        String code = resetReq.get("code");
        String newPassword = resetReq.get("newPassword");

        if (phone == null || code == null || newPassword == null) {
            return "参数不完整";
        }

        if (newPassword.length() < 6) {
            return "密码长度不能少于6位";
        }

        VerifyCode latestCode = verifyCodeMapper.findLatestByPhone(phone);
        if (latestCode == null || !latestCode.getCode().equals(code)) {
            return "验证码错误";
        }
        // 检查验证码是否在1分钟内有效
        if (!latestCode.getCreateTime().plusMinutes(1).isAfter(LocalDateTime.now())) {
            return "验证码已过期";
        }

        User user = userMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<User>().eq("phone", phone));
        if (user == null) {
            return "该手机号未注册";
        }

        user.setPassword(newPassword);
        userMapper.updateById(user);
        return "密码重置成功";
    }
}
