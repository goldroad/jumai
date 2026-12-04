package com.jumai.ticket;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan("com.jumai.ticket.mapper")
public class JumaiTicketApplication {
    public static void main(String[] args) {
        SpringApplication.run(JumaiTicketApplication.class, args);
    }
}
