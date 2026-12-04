package com.jumai.ticket.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;

@Data
@TableName("coupon")
public class Coupon {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String code; // 优惠券代码
    private String type;
    private BigDecimal discount;
    private BigDecimal minSpend;
    private Integer stock;
    private String description; // 优惠券描述
}
