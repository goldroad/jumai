package com.jumai.ticket.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("verify_code")
public class VerifyCode {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String phone;
    private String code;
    private LocalDateTime createTime;
}
