package com.jumai.ticket.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.jumai.ticket.entity.Coupon;
import com.jumai.ticket.entity.Orders;
import com.jumai.ticket.entity.Ticket;
import com.jumai.ticket.entity.User;
import com.jumai.ticket.entity.UserCoupon;
import com.jumai.ticket.mapper.CouponMapper;
import com.jumai.ticket.mapper.OrdersMapper;
import com.jumai.ticket.mapper.TicketMapper;
import com.jumai.ticket.mapper.UserCouponMapper;
import com.jumai.ticket.mapper.UserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Tag(name = "业务功能", description = "包含 API6, 超卖, 签到漏洞等")
@RestController
@RequestMapping("/api")
@Slf4j
public class BusinessController {

    @Autowired
    private CouponMapper couponMapper;

    @Autowired
    private UserCouponMapper userCouponMapper;

    @Autowired
    private TicketMapper ticketMapper;

    @Autowired
    private OrdersMapper ordersMapper;

    @Autowired
    private UserMapper userMapper;

    @Operation(summary = "领取优惠券 (API6: 敏感业务流无限制访问 - 并发领取)")
    @PostMapping("/coupon/receive")
    public String receiveCoupon(@RequestParam Long couponId) {
        // 漏洞演示: 系统未加锁，导致用户可以领取多张优惠券 (超出限制)
        Long userId = StpUtil.getLoginIdAsLong();
        
        // 检查是否已领取
        long count = userCouponMapper.selectCount(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<UserCoupon>()
                .eq("user_id", userId).eq("coupon_id", couponId));
        
        if (count >= 1) {
            return "您已经领取过该优惠券了";
        }

        // 模拟网络延迟，增加并发冲突概率
        try { Thread.sleep(100); } catch (InterruptedException e) {}

        UserCoupon uc = new UserCoupon();
        uc.setUserId(userId);
        uc.setCouponId(couponId);
        uc.setStatus(0);
        userCouponMapper.insert(uc);
        
        return "领取成功";
    }

    @Operation(summary = "检查优惠券是否已领取")
    @GetMapping("/coupon/check/{couponId}")
    public java.util.Map<String, Boolean> checkCouponReceived(@PathVariable Long couponId) {
        Long userId = StpUtil.getLoginIdAsLong();
        long count = userCouponMapper.selectCount(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<UserCoupon>()
                .eq("user_id", userId).eq("coupon_id", couponId));
        java.util.Map<String, Boolean> result = new java.util.HashMap<>();
        result.put("received", count >= 1);
        return result;
    }

    @Operation(summary = "获取所有优惠券 (管理员用)")
    @GetMapping("/admin/coupon/list")
    public Map<String, Object> listAllCoupons(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size) {
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<Coupon> couponPage = new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size);
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<Coupon> result = couponMapper.selectPage(couponPage, null);
        Map<String, Object> response = new java.util.HashMap<>();
        response.put("records", result.getRecords());
        response.put("total", result.getTotal());
        response.put("pages", result.getPages());
        response.put("current", result.getCurrent());
        response.put("size", result.getSize());
        return response;
    }

    @Operation(summary = "新增/更新优惠券 (管理员用)")
    @PostMapping("/admin/coupon/save")
    public String saveCoupon(@RequestBody Coupon coupon) {
        if (coupon.getId() == null) {
            couponMapper.insert(coupon);
        } else {
            couponMapper.updateById(coupon);
        }
        return "优惠券保存成功";
    }

    @Operation(summary = "删除优惠券 (管理员用)")
    @DeleteMapping("/admin/coupon/delete/{id}")
    public String deleteCoupon(@PathVariable Long id) {
        couponMapper.deleteById(id);
        return "优惠券删除成功";
    }

    @Operation(summary = "获取用户拥有的优惠券")
    @GetMapping("/user/coupon/my")
    public java.util.List<UserCoupon> getMyCoupons() {
        Long userId = StpUtil.getLoginIdAsLong();
        return userCouponMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<UserCoupon>().eq("user_id", userId));
    }

    @Operation(summary = "支付订单")
    @PostMapping("/pay")
    @Transactional
    public String payOrder(@RequestParam Long orderId, @RequestParam(required = false) Long couponId) {
        Long userId = StpUtil.getLoginIdAsLong();
        User user = userMapper.selectById(userId);
        
        Orders order = ordersMapper.selectById(orderId);
        if (order == null) {
            return "订单不存在";
        }
        
        if (!order.getUserId().equals(userId)) {
            return "无权支付此订单";
        }
        
        if (!"pending".equals(order.getStatus())) {
            return "订单已支付或状态异常";
        }
        
        Ticket ticket = ticketMapper.selectById(order.getTicketId());
        double finalAmount = order.getAmount().doubleValue();
        
        // 使用优惠券
        if (couponId != null && couponId > 0) {
            UserCoupon userCoupon = userCouponMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<UserCoupon>()
                    .eq("user_id", userId)
                    .eq("coupon_id", couponId)
            );
            
            if (userCoupon != null) {
                Coupon coupon = couponMapper.selectById(couponId);
                if (coupon != null) {
                    // 计算折扣
                    if ("cash".equals(coupon.getType())) {
                        finalAmount = finalAmount - coupon.getDiscount().doubleValue();
                    } else if ("full_reduction".equals(coupon.getType())) {
                        finalAmount = finalAmount - coupon.getDiscount().doubleValue();
                    }
                    if (finalAmount < 0) finalAmount = 0;
                    
                    // 删除用户优惠券
                    userCouponMapper.deleteById(userCoupon.getId());
                }
            }
        }
        
        // 检查余额是否足够
        if (user.getBalance().doubleValue() < finalAmount) {
            return "余额不足，当前余额: " + user.getBalance() + "元，需要: " + finalAmount + "元";
        }
        
        // 扣减余额
        user.setBalance(user.getBalance().subtract(new BigDecimal(finalAmount)));
        userMapper.updateById(user);
        
        // 更新订单状态
        order.setStatus("paid");
        order.setAmount(BigDecimal.valueOf(finalAmount));
        order.setPayTime(LocalDateTime.now());
        ordersMapper.updateById(order);
        
        return "支付成功";
    }

    @Operation(summary = "取消未支付订单并释放库存")
    @PostMapping("/order/cancel/{orderId}")
    @Transactional
    public String cancelOrder(@PathVariable Long orderId) {
        Long userId = StpUtil.getLoginIdAsLong();

        Orders order = ordersMapper.selectById(orderId);
        if (order == null) {
            return "订单不存在";
        }
        if (!order.getUserId().equals(userId)) {
            return "无权取消此订单";
        }
        if (!"pending".equals(order.getStatus())) {
            return "仅支持取消未支付订单";
        }

        Ticket ticket = ticketMapper.selectById(order.getTicketId());
        if (ticket != null) {
            ticket.setStock(ticket.getStock() + 1);
            ticketMapper.updateById(ticket);
        }

        order.setStatus("cancelled");
        ordersMapper.updateById(order);
        return "取消成功";
    }

    @Operation(summary = "购买结算 (API6: 条件竞争 - 超卖)")
    @PostMapping("/checkout")
    @Transactional
    public String checkout(@RequestParam Long ticketId) {
        // 漏洞演示: 在库存只有1件时，同时发送10个结算请求。造成商品超发。
        Long userId = StpUtil.getLoginIdAsLong();
        User user = userMapper.selectById(userId);
        if (user.getIdCard() == null || user.getIdCard().trim().isEmpty()) {
            return "请先填写身份证号后再下单";
        }
        if (user.getAddress() == null || user.getAddress().trim().isEmpty()) {
            return "请先填写联系地址后再下单";
        }

        Ticket ticket = ticketMapper.selectById(ticketId);
        
        if (ticket.getStock() <= 0) {
            return "库存不足";
        }

        // 模拟处理耗时
        try { Thread.sleep(200); } catch (InterruptedException e) {}

        // 扣减库存
        ticket.setStock(ticket.getStock() - 1);
        ticketMapper.updateById(ticket);

        // 创建订单
        Orders order = new Orders();
        order.setUserId(userId);
        order.setTicketId(ticketId);
        order.setAmount(ticket.getPrice());
        order.setStatus("pending");
        ordersMapper.insert(order);

        return "下单成功，订单号: " + order.getId();
    }

    @Operation(summary = "签到领积分 (逻辑漏洞: 无限制刷量)")
    @PostMapping("/user/checkin")
    public String checkin() {
        // 漏洞演示: 签到（兑换积分）无限制刷量，没有日期校验
        Long userId = StpUtil.getLoginIdAsLong();
        User user = userMapper.selectById(userId);
        user.setPoints(user.getPoints() + 10);
        userMapper.updateById(user);
        return "签到成功，获得10积分，当前积分: " + user.getPoints();
    }
}
