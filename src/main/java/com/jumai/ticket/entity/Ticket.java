package com.jumai.ticket.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("ticket")
public class Ticket {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String category;
    private String name;
    private LocalDateTime showTime;
    private BigDecimal price;
    private Integer stock;
    private String imageUrl;
    private String description;
    private Integer isSeckill;
    private LocalDateTime seckillStart;
    private LocalDateTime seckillEnd;
}
