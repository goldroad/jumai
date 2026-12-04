package com.jumai.ticket.config;

import cn.dev33.satoken.stp.StpInterface;
import com.jumai.ticket.entity.User;
import com.jumai.ticket.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class StpInterfaceImpl implements StpInterface {

    @Autowired
    private UserMapper userMapper;

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return new ArrayList<>();
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        User user = userMapper.selectById(loginId.toString());
        List<String> list = new ArrayList<>();
        if (user != null) {
            list.add(user.getRole());
        }
        return list;
    }
}
