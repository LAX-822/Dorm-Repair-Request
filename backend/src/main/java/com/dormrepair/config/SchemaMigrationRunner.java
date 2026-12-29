package com.dormrepair.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 启动时自动检查并幂等补齐增量业务字段，避免本地已有数据库直接启动后端时出现缺列报错。
 */
@Component
public class SchemaMigrationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaMigrationRunner.class);

    private final DataSource dataSource;

    public SchemaMigrationRunner(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        try (Connection connection = dataSource.getConnection()) {
            ensureColumn(connection, "repair_order", "contact_phone",
                    "ALTER TABLE repair_order ADD COLUMN contact_phone VARCHAR(20) DEFAULT NULL COMMENT '报修联系电话' AFTER urgency");
            ensureColumn(connection, "repair_order", "expected_time_slot",
                    "ALTER TABLE repair_order ADD COLUMN expected_time_slot VARCHAR(50) DEFAULT NULL COMMENT '期望上门时段' AFTER contact_phone");
            ensureColumn(connection, "repair_order", "last_remind_time",
                    "ALTER TABLE repair_order ADD COLUMN last_remind_time DATETIME DEFAULT NULL COMMENT '最近催单时间' AFTER expected_time_slot");
            ensureColumn(connection, "repair_attachment", "stage",
                    "ALTER TABLE repair_attachment ADD COLUMN stage VARCHAR(20) NOT NULL DEFAULT 'REPORT' COMMENT 'REPORT 报修故障图 / RESOLVE 维修完工图' AFTER uploader_id");
        } catch (Exception ex) {
            log.warn("启动阶段数据库增量字段检查已跳过（数据库可能暂未就绪）: {}", ex.getMessage());
        }
    }

    private void ensureColumn(Connection connection, String table, String column, String alterSql) throws SQLException {
        String checkSql = """
                SELECT COUNT(*)
                FROM information_schema.columns
                WHERE table_schema = DATABASE()
                  AND table_name = ?
                  AND column_name = ?
                """;
        try (PreparedStatement ps = connection.prepareStatement(checkSql)) {
            ps.setString(1, table);
            ps.setString(2, column);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    return;
                }
            }
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute(alterSql);
            log.info("已自动补齐数据库字段 {}.{}", table, column);
        }
    }
}
