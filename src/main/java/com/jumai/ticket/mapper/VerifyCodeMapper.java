package com.jumai.ticket.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jumai.ticket.entity.VerifyCode;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface VerifyCodeMapper extends BaseMapper<VerifyCode> {
    
    @Select("SELECT * FROM verify_code WHERE phone = #{phone} ORDER BY create_time DESC LIMIT 1")
    VerifyCode findLatestByPhone(String phone);
}
