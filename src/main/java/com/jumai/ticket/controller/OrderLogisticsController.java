package com.jumai.ticket.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jumai.ticket.entity.Logistics;
import com.jumai.ticket.entity.Orders;
import com.jumai.ticket.entity.Ticket;
import com.jumai.ticket.mapper.LogisticsMapper;
import com.jumai.ticket.mapper.OrdersMapper;
import com.jumai.ticket.mapper.TicketMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Tag(name = "订单与物流", description = "包含 API1, API9, API10, 逻辑漏洞等")
@RestController
@RequestMapping("/api")
@Slf4j
public class OrderLogisticsController {

    @Autowired
    private OrdersMapper ordersMapper;

    @Autowired
    private LogisticsMapper logisticsMapper;

    @Autowired
    private TicketMapper ticketMapper;

    @Operation(summary = "查询订单详情 (API1: BOLA)")
    @GetMapping("/order/{orderId}")
    public Orders getOrder(@PathVariable Long orderId) {
        return ordersMapper.selectOrderWithTicket(orderId);
    }

    @Operation(summary = "更新订单状态 (管理员用)")
    @PostMapping("/admin/order/update-status")
    public String updateOrderStatus(@RequestParam Long orderId, @RequestParam String status) {
        Orders order = ordersMapper.selectById(orderId);
        if (order != null) {
            // 已完成的订单不能退款
            if ("completed".equals(order.getStatus()) && "refunded".equals(status)) {
                return "已完成的订单不能退款";
            }
            if ("paid".equals(status) && order.getPayTime() == null) {
                order.setPayTime(LocalDateTime.now());
            }
            order.setStatus(status);
            ordersMapper.updateById(order);
            return "订单状态更新成功";
        }
        return "订单不存在";
    }

    @Operation(summary = "查询物流详情 (API1: BOLA)")
    @GetMapping("/logistics/{logisticsId}")
    public Logistics getLogistics(@PathVariable Long logisticsId) {
        // 漏洞演示: 路径参数为物流记录内部主键，修改该 ID 即可查看其他人的物流信息 (API1)
        return logisticsMapper.selectById(logisticsId);
    }

    @Operation(summary = "添加/更新物流轨迹 (管理员用)")
    @PostMapping("/admin/logistics/save")
    public String saveLogistics(@RequestBody Logistics logistics) {
        if (logistics.getId() == null) {
            logisticsMapper.insert(logistics);
            // 回写订单关联的物流内部主键与运单号
            Orders order = ordersMapper.selectById(logistics.getOrderId());
            if (order != null) {
                order.setLogisticsId(logistics.getId());
                order.setWaybillNo(logistics.getWaybillNo());
                ordersMapper.updateById(order);
            }
        } else {
            logisticsMapper.updateById(logistics);
        }
        return "物流信息保存成功";
    }

    @Operation(summary = "申请退款")
    @PostMapping("/order/refund/{orderId}")
    public String refund(@PathVariable Long orderId) {
        Orders order = ordersMapper.selectById(orderId);
        if (order != null) {
            // 已完成的订单不能退款
            if ("completed".equals(order.getStatus())) {
                return "已完成的订单不能退款";
            }
            order.setStatus("refunded");
            ordersMapper.updateById(order);
            return "退款成功";
        }
        return "订单不存在";
    }

    @Operation(summary = "查询订单列表 (旧版 - API9: 资产管理不当)")
    @GetMapping("/v1/order/list")
    public Map<String, Object> listOrdersV1(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size) {
        Page<Orders> orderPage = new Page<>(page, size);
        Page<Orders> result = ordersMapper.selectPage(orderPage, new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Orders>().orderByDesc("id"));
        Map<String, Object> response = new java.util.HashMap<>();
        response.put("records", result.getRecords());
        response.put("total", result.getTotal());
        response.put("pages", result.getPages());
        response.put("current", result.getCurrent());
        response.put("size", result.getSize());
        return response;
    }

    @Operation(summary = "查询订单列表 (新版)")
    @GetMapping("/v2/order/list")
    public Map<String, Object> listOrdersV2(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size) {
        StpUtil.checkLogin();
        Long userId = StpUtil.getLoginIdAsLong();
        Page<Orders> orderPage = new Page<>(page, size);
        Page<Orders> result = ordersMapper.selectPage(orderPage, new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Orders>().eq("user_id", userId).orderByDesc("id"));
        List<Orders> records = result.getRecords();
        if (records != null && !records.isEmpty()) {
            List<Long> ticketIds = records.stream()
                    .map(Orders::getTicketId)
                    .filter(id -> id != null && id > 0)
                    .distinct()
                    .collect(Collectors.toList());
            if (!ticketIds.isEmpty()) {
                Map<Long, Ticket> ticketMap = ticketMapper.selectBatchIds(ticketIds).stream()
                        .filter(t -> t != null && t.getId() != null)
                        .collect(Collectors.toMap(Ticket::getId, Function.identity(), (a, b) -> a));
                for (Orders order : records) {
                    Ticket t = ticketMap.get(order.getTicketId());
                    if (t != null) {
                        order.setTicketName(t.getName());
                    }
                }
            }
        }
        Map<String, Object> response = new java.util.HashMap<>();
        response.put("records", records);
        response.put("total", result.getTotal());
        response.put("pages", result.getPages());
        response.put("current", result.getCurrent());
        response.put("size", result.getSize());
        return response;
    }

    @Operation(summary = "接收物流状态更新 (API10: 不安全的 API 消费 - Fastjson 反序列化)")
    @PostMapping("/logistics/update")
    public String updateLogistics(@RequestBody String jsonData) {
        // 漏洞演示: 模拟调用第三方物流系统 API 更新状态。
        // 攻击者黑掉物流系统，返回一个恶意的序列化对象，导致 RCE。
        // 使用 Fastjson 1.2.83 (虽然修复了大部分，但演示用途) 
        // 关键点在于使用了 JSON.parseObject(jsonData, Object.class) 开启了 autotype
        try {
            // 模拟不安全的反序列化
            Object obj = JSON.parse(jsonData);
            log.info("接收到物流更新: {}", obj);
            return "更新成功";
        } catch (Exception e) {
            return "更新失败: " + e.getMessage();
        }
    }
}
