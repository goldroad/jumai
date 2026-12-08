package com.jumai.ticket.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.Environment;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 数据库预创建监听器
 * 在 Spring 上下文初始化之前（HikariCP 连接池创建之前），
 * 使用标准 JDBC 直连 MySQL 实例，确保目标数据库存在。
 * <p>
 * 解决的问题：
 * Spring Boot 启动时 HikariCP 会先尝试连接 target database，
 * 如果库不存在则直接启动失败，导致 init.sql 中的 CREATE DATABASE 永远无法执行。
 * <p>
 * 工作流程：
 * 1. 监听 ApplicationEnvironmentPreparedEvent（Environment 已就绪、ApplicationContext 尚未创建）
 * 2. 从 Environment 读取 datasource URL / username / password
 * 3. 解析 URL 提取 host:port 和 database name
 * 4. 构造不带 database 的 JDBC URL，直连 MySQL 实例
 * 5. 执行 CREATE DATABASE IF NOT EXISTS
 * <p>
 * Author: 八方网域-无涯
 */
public class DatabaseInitListener implements ApplicationListener<ApplicationEnvironmentPreparedEvent> {

    private static final Logger log = LoggerFactory.getLogger(DatabaseInitListener.class);

    // 匹配 jdbc:mysql://host:port/dbname?params
    private static final Pattern JDBC_URL_PATTERN = Pattern.compile(
            "^jdbc:mysql://([^:/]+)(?::(\\d+))?(/([^?]*))?(\\?.*)?$",
            Pattern.CASE_INSENSITIVE
    );

    @Override
    public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
        Environment env = event.getEnvironment();

        String datasourceUrl = env.getProperty("spring.datasource.url");
        String username = env.getProperty("spring.datasource.username");
        String password = env.getProperty("spring.datasource.password");

        if (datasourceUrl == null || datasourceUrl.trim().isEmpty()) {
            log.warn("[DatabaseInit] spring.datasource.url 未配置，跳过数据库预创建");
            return;
        }

        try {
            ensureDatabaseExists(datasourceUrl, username, password);
        } catch (Exception e) {
            // 这里不能抛出异常，否则 Spring 连 Environment 都还没完全初始化好会更乱
            // 只打印警告，让 Spring 继续启动，后续 HikariCP 会给出更明确的错误
            log.error("[DatabaseInit] 数据库预创建失败: {} —— 应用将继续启动，若库仍不存在 HikariCP 初始化会失败。" +
                      "请确认 MySQL 已启动且账号密码正确。", e.getMessage());
        }
    }

    /**
     * 确保目标数据库存在。
     * 解析 JDBC URL，构造不带 database 的连接直连 MySQL 实例，执行 CREATE DATABASE IF NOT EXISTS。
     */
    private void ensureDatabaseExists(String datasourceUrl, String username, String password) throws Exception {
        Matcher matcher = JDBC_URL_PATTERN.matcher(datasourceUrl.trim());
        if (!matcher.matches()) {
            log.warn("[DatabaseInit] 无法解析 JDBC URL 格式: {}，跳过预创建", datasourceUrl);
            return;
        }

        String host = matcher.group(1);
        String port = matcher.group(2);
        String dbPath = matcher.group(4);   // /dbname 部分
        String query = matcher.group(5);    // ?xxx 参数部分

        if (dbPath == null || dbPath.trim().isEmpty()) {
            // URL 里没有指定数据库，不需要预创建
            log.info("[DatabaseInit] JDBC URL 未指定数据库，跳过预创建");
            return;
        }

        String databaseName = dbPath.startsWith("/") ? dbPath.substring(1) : dbPath;
        // 去掉可能的 schema/catalog 后缀
        int dotIdx = databaseName.indexOf('.');
        if (dotIdx > 0) {
            databaseName = databaseName.substring(0, dotIdx);
        }

        String portPart = (port != null && !port.trim().isEmpty()) ? port : "3306";

        // 构造不带数据库的 JDBC URL —— 连 MySQL 实例本身
        StringBuilder adminUrl = new StringBuilder("jdbc:mysql://");
        adminUrl.append(host).append(':').append(portPart).append('/');
        if (query != null && !query.trim().isEmpty()) {
            adminUrl.append(query);
        } else {
            // 加上安全默认参数
            adminUrl.append("?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true");
        }

        log.info("[DatabaseInit] 正在预创建数据库 '{}' —— 连接 {} (用户: {})",
                databaseName, host + ":" + portPart, username);

        // 加载 MySQL 驱动（避免找不到 Driver 类）
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException cnfe) {
            log.warn("[DatabaseInit] 未找到 MySQL 驱动类 com.mysql.cj.jdbc.Driver，尝试旧版 com.mysql.jdbc.Driver");
            try {
                Class.forName("com.mysql.jdbc.Driver");
            } catch (ClassNotFoundException e) {
                throw new RuntimeException("MySQL JDBC 驱动未在 classpath 中", e);
            }
        }

        try (Connection conn = DriverManager.getConnection(adminUrl.toString(), username, password);
             Statement stmt = conn.createStatement()) {

            String createSql = "CREATE DATABASE IF NOT EXISTS `" + databaseName + "` " +
                    "DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci";
            stmt.execute(createSql);
            log.info("[DatabaseInit] ✅ 数据库 '{}' 已确认存在（CREATE DATABASE IF NOT EXISTS 执行成功）", databaseName);

        } catch (Exception e) {
            log.error("[DatabaseInit] ❌ 创建数据库失败: {}", e.getMessage());
            throw e; // 重新抛出让上层决定是否阻断
        }
    }
}
