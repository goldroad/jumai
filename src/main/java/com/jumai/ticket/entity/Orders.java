package com.jumai.ticket.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("orders")
public class Orders {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long ticketId;
    private BigDecimal amount;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime payTime;
    private Long logisticsId;
    private String waybillNo;

    @TableField(exist = false)
    private String ticketName;

    @TableField(exist = false)
    private String ticketCategory;

    @TableField(exist = false)
    private LocalDateTime ticketShowTime;

    @TableField(exist = false)
    private BigDecimal ticketPrice;

    @TableField(exist = false)
    private String ticketDescription;
}
