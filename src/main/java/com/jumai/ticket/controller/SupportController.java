package com.jumai.ticket.controller;

import com.jumai.ticket.entity.VerifyCode;
import com.jumai.ticket.mapper.VerifyCodeMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

@Tag(name = "模拟辅助", description = "验证码查看、物流 Mock 等")
@RestController
@RequestMapping("/api")
@Slf4j
public class SupportController {

    @Autowired
    private VerifyCodeMapper verifyCodeMapper;

    @Operation(summary = "发送验证码 (模拟)")
    @PostMapping("/verify-code/send")
    public String sendCode(@RequestParam String phone) {
        try {
            log.info("正在发送验证码到手机: {}", phone);
            // 生成4位数字验证码
            String code = String.format("%04d", new Random().nextInt(10000));
            VerifyCode vc = new VerifyCode();
            vc.setPhone(phone);
            vc.setCode(code);
            vc.setCreateTime(LocalDateTime.now());
            int result = verifyCodeMapper.insert(vc);
            log.info("验证码保存结果: {}", result);
            return "验证码已发送 (有效期1分钟)";
        } catch (Exception e) {
            log.error("发送验证码失败", e);
            return "发送失败: " + e.getMessage();
        }
    }

    @Operation(summary = "查看已发送的验证码 (导航条页面调用)")
    @GetMapping("/verify-code/view")
    public List<VerifyCode> viewCodes() {
        return verifyCodeMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<VerifyCode>().orderByDesc("create_time"));
    }

    @Operation(summary = "校验手机验证码 (换绑手机号等场景)")
    @PostMapping("/verify-code/check")
    public String checkCode(@RequestParam String phone, @RequestParam String code) {
        VerifyCode latestCode = verifyCodeMapper.findLatestByPhone(phone);
        if (latestCode == null || !latestCode.getCode().equals(code)) {
            return "验证码错误";
        }
        if (!latestCode.getCreateTime().plusMinutes(1).isAfter(LocalDateTime.now())) {
            return "验证码已过期";
        }
        return "验证成功";
    }

    @Operation(summary = "第三方物流 Mock 接口")
    @GetMapping("/support/mock-logistics")
    public String mockLogistics(@RequestParam String orderId) {
        String[] statuses = {"已揽收", "运输中", "到达北京分拨中心", "派送中", "已签收"};
        String status = statuses[new Random().nextInt(statuses.length)];
        return "{\"orderId\": \"" + orderId + "\", \"status\": \"" + status + "\", \"time\": \"" + LocalDateTime.now() + "\"}";
    }
}
