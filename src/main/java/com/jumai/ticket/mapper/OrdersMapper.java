package com.jumai.ticket.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jumai.ticket.entity.Orders;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface OrdersMapper extends BaseMapper<Orders> {

    @Select("SELECT "
            + "o.*, "
            + "t.name AS ticketName, "
            + "t.category AS ticketCategory, "
            + "t.show_time AS ticketShowTime, "
            + "t.price AS ticketPrice, "
            + "t.description AS ticketDescription "
            + "FROM orders o "
            + "LEFT JOIN ticket t ON o.ticket_id = t.id "
            + "WHERE o.id = #{orderId}")
    Orders selectOrderWithTicket(Long orderId);
}
