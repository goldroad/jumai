package com.jumai.ticket.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * 启动时只做数据量检查，不再自动写入数据。
 * <p>
 * 数据初始化 / 重置由用户手动触发：GET /api/system/init-db
 * （该接口执行 init.sql 建表后调用 {@link #forceReseed()} 补齐到 50000 条）。
 * <p>
 * 这样可以避免"每次重启自动清库/自动补数据"，
 * 启动阶段对数据库只读，不影响已有业务数据。
 * <p>
 * Author: 八方网域-无涯
 */
@Component
public class TicketDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(TicketDataSeeder.class);

    /** 目标条数：init.sql 提供 13 条 demo，本 Seeder 补齐到 50000 */
    private static final int TOTAL_TARGET = 50000;
    /** SQL 文件：Python 脚本生成，每行 1000 VALUES */
    private static final String BATCH_SQL = "ticket_49987_batch.sql";

    private final JdbcTemplate jdbcTemplate;

    /** 防止 init-db 接口和启动 run() 并发时，两个 Seeder 同时跑导致主键冲突 */
    private volatile boolean reseeding = false;

    public TicketDataSeeder(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // ========================================================================
    // CommandLineRunner — Spring 启动时只做检查，不写数据
    // ========================================================================
    @Override
    public void run(String... args) {
        try {
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ticket", Integer.class);
            count = count == null ? 0 : count;
            log.info("[Seeder] 启动检查：ticket 表当前 {} 条。启动阶段不自动写入数据，" +
                    "如需初始化 / 重置请手动访问 GET /api/system/init-db", count);
        } catch (Exception e) {
            log.warn("[Seeder] ticket 表不可读（数据库可能尚未初始化）。" +
                    "请访问 GET /api/system/init-db 手动初始化数据库。原因: {}", e.getMessage());
        }
    }

    // ========================================================================
    // 供外部（如 /api/system/init-db）手动触发
    // ========================================================================

    /**
     * 强制补齐（不管当前 ticket 有多少条）—— init-db 接口 DROP TABLE 后调用。
     * 防止和并发的启动 seeder 互斥，内部有锁。
     */
    public void forceReseed() {
        if (reseeding) {
            log.warn("[Seeder] 已有 Seeder 任务在运行，本次 forceReseed() 跳过，等当前任务跑完即可");
            return;
        }
        log.info("[Seeder] forceReseed() 触发 —— 开始补齐 ticket 到 {} 条", TOTAL_TARGET);
        doSeedingAsync();
    }

    // ========================================================================
    // 内部实现
    // ========================================================================

    /**
     * 异步后台线程执行补齐。读 SQL 文件 + JDBC batch。
     */
    private void doSeedingAsync() {
        reseeding = true;
        Thread seederThread = new Thread(() -> {
            try {
                long start = System.currentTimeMillis();
                List<String> statements = loadStatements();
                log.info("[Seeder] 已读取 {} 个 INSERT，开始分批执行 ...", statements.size());

                int totalRows = 0;
                int batchOk = 0;
                try (Connection conn = jdbcTemplate.getDataSource().getConnection()) {
                    int jdbcBatchSize = 10;
                    List<String> batch = new ArrayList<>(jdbcBatchSize);

                    for (int i = 0; i < statements.size(); i++) {
                        batch.add(statements.get(i));

                        if (batch.size() >= jdbcBatchSize || i == statements.size() - 1) {
                            int[] results = executeBatch(conn, batch);
                            int sum = 0;
                            for (int r : results) {
                                if (r > 0) sum += r;
                            }
                            totalRows += sum;
                            batchOk++;
                            batch.clear();

                            if (batchOk % 5 == 0) {
                                long elapse = System.currentTimeMillis() - start;
                                log.info("[Seeder] 进度: {} inserts done (≈{} rows), 耗时 {}ms",
                                        batchOk, totalRows, elapse);
                            }
                        }
                    }
                }

                long totalElapse = System.currentTimeMillis() - start;
                log.info("[Seeder] ✅ 完成！插入 {} 行，耗时 {} ms", totalRows, totalElapse);
            } catch (Exception e) {
                log.error("[Seeder] ❌ 补齐失败: {}", e.getMessage(), e);
            } finally {
                reseeding = false;
            }
        }, "TicketDataSeeder");
        seederThread.setDaemon(true);
        seederThread.start();
    }

    /** 从 classpath 加载 SQL 文件，按分号切分成独立 INSERT 语句。 */
    private List<String> loadStatements() throws Exception {
        List<String> result = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inSingleQuote = false;

        try (InputStream is = new ClassPathResource(BATCH_SQL).getInputStream();
             BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {

            String line;
            while ((line = br.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                    continue;
                }
                for (char c : line.toCharArray()) {
                    if (c == '\'') {
                        inSingleQuote = !inSingleQuote;
                        sb.append(c);
                    } else if (c == ';' && !inSingleQuote) {
                        String stmt = sb.toString().trim();
                        if (!stmt.isEmpty()) result.add(stmt);
                        sb.setLength(0);
                    } else {
                        sb.append(c);
                    }
                }
                sb.append('\n');
            }
            String tail = sb.toString().trim();
            if (!tail.isEmpty()) result.add(tail);
        }
        return result;
    }

    /** JDBC batch execute。 */
    private int[] executeBatch(Connection conn, List<String> statements) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            for (String s : statements) stmt.addBatch(s);
            return stmt.executeBatch();
        }
    }
}
