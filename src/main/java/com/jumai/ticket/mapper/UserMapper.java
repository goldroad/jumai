package com.jumai.ticket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jumai.ticket.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserMapper extends BaseMapper<User> {

    // 故意引入 SQL 注入漏洞: 使用 ${} 而不是 #{}
    // ${} 为字符串直接拼接，不经过 JDBC 预编译，用户输入会原样进入 SQL 语句
    // 安全写法: LIKE CONCAT('%', #{username}, '%')
    @Select("SELECT * FROM user WHERE username LIKE '%${username}%'")
    List<User> findByUsernameVulnerable(@Param("username") String username);
}
