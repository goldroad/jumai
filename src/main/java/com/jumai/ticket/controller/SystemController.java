package com.jumai.ticket.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.PostConstruct;
import javax.servlet.http.HttpServletRequest;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

@Tag(name = "系统管理", description = "数据库初始化等功能")
@RestController
@RequestMapping("/api/system")
@Slf4j
public class SystemController {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private com.jumai.ticket.config.TicketDataSeeder ticketDataSeeder;

    @PostConstruct
    public void ensureOrdersPayTimeColumnOnStartup() {
        ensureOrdersPayTimeColumn();
    }

    @Operation(summary = "数据库初始化/重置")
    @GetMapping("/init-db")
    public ResponseEntity<String> initDb(HttpServletRequest request) {
        String message;
        boolean success;
        try {
            ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
            populator.addScript(new ClassPathResource("init.sql"));
            populator.execute(dataSource);
            log.info("数据库初始化成功（DROP + CREATE + demo 数据）");

            // 初始化完后，补齐 ticket 到 50000 条
            ticketDataSeeder.forceReseed();

            message = "数据库初始化成功，正在后台补齐 ticket 到 50000 条...";
            success = true;
        } catch (Exception e) {
            log.error("数据库初始化失败", e);
            message = "数据库初始化失败: " + e.getMessage();
            success = false;
        }

        // 携带 satoken 的 AJAX 请求返回纯文本；浏览器直接打开接口时返回带倒计时的 HTML 页面
        String token = request.getHeader("satoken");
        if (token != null && !token.isEmpty()) {
            return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/plain;charset=UTF-8"))
                .body(message);
        }
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType("text/html;charset=UTF-8"))
            .body(buildResetPage(success, message));
    }

    /**
     * 初始化结果页面：成功时 5 秒后自动返回首页；失败时仅给出返回入口。
     */
    private String buildResetPage(boolean success, String message) {
        String safeMessage = escapeHtml(message);
        String body = success
            ? "<h3>数据库初始化成功</h3>"
                + "<p>正在后台补齐 ticket 到 50000 条...</p>"
                + "<p><span id=\"countdown\">5</span> 秒后自动返回首页，<a href=\"/index.html\">立即返回</a></p>"
            : "<h3>数据库初始化失败</h3>"
                + "<p>" + safeMessage + "</p>"
                + "<p><a href=\"/index.html\">返回首页</a></p>";

        String script = success
            ? "<script>"
                + "var n = 5; var el = document.getElementById('countdown');"
                + "var timer = setInterval(function () { n--; if (el) el.textContent = n;"
                + "if (n <= 0) { clearInterval(timer); location.href = '/index.html'; } }, 1000);"
                + "</script>"
            : "";

        String refresh = success ? "<meta http-equiv=\"refresh\" content=\"5;url=/index.html\">" : "";

        return "<!DOCTYPE html>"
            + "<html lang=\"zh-CN\"><head><meta charset=\"UTF-8\">" + refresh
            + "<title>数据库初始化 - 巨麦票务</title>"
            + "<style>"
            + "body{font-family:Arial,'Microsoft YaHei',sans-serif;background:#f5f6f8;color:#333;"
            + "display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0;}"
            + ".box{background:#fff;border:1px solid #e3e6ea;border-radius:8px;padding:36px 44px;"
            + "text-align:center;max-width:480px;}"
            + "h3{margin:0 0 12px;font-size:20px;}p{color:#555;margin:8px 0;}"
            + ".count{font-weight:bold;color:#1976d2;}a{color:#1976d2;text-decoration:none;}"
            + "</style></head><body><div class=\"box\">" + body + "</div>" + script + "</body></html>";
    }

    private String escapeHtml(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;")
            .replace(">", "&gt;").replace("\"", "&quot;");
    }

    @Operation(summary = "修复 orders.pay_time 字段缺失")
    @GetMapping("/fix-orders-pay-time")
    public String fixOrdersPayTime() {
        return ensureOrdersPayTimeColumn();
    }

    private String ensureOrdersPayTimeColumn() {
        try (Connection connection = dataSource.getConnection()) {
            if (!tableExists(connection, "orders")) {
                log.info("orders 表不存在，跳过 pay_time 字段检查");
                return "orders 表不存在，已跳过";
            }

            if (columnExists(connection, "orders", "pay_time")) {
                return "orders.pay_time 已存在，无需修复";
            }

            try (Statement statement = connection.createStatement()) {
                statement.execute("ALTER TABLE `orders` ADD COLUMN `pay_time` DATETIME NULL COMMENT '支付时间'");
            }
            log.info("已补齐 orders.pay_time 字段");
            return "已补齐 orders.pay_time 字段";
        } catch (Exception e) {
            log.warn("检查/修复 orders.pay_time 字段失败: {}", e.getMessage());
            return "修复失败: " + e.getMessage();
        }
    }

    private boolean tableExists(Connection connection, String tableName) throws Exception {
        String sql = "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, tableName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private boolean columnExists(Connection connection, String tableName, String columnName) throws Exception {
        String sql = "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, tableName);
            ps.setString(2, columnName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }
}
