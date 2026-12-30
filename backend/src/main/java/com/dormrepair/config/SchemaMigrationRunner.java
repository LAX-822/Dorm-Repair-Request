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
 * 数据库表结构启动期自动增量迁移组件（对应成员 5 数据库平滑演进职责）。
 * <p>
 * 功能作用：
 * 在 Spring Boot 启动完成后自动连接 MySQL，通过查询 {@code information_schema.columns} 元数据表，
 * 幂等地检测并补齐后续迭代新增的业务列（如报修联系电话、期望上门时段、最近催单时间、附件双阶段标识）。
 * 这样在多成员、多设备演示或旧数据库直接升级代码时，无需手工执行 ALTER TABLE 也不会发生缺列 SQL 异常。
 */
@Component
public class SchemaMigrationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaMigrationRunner.class);

    private final DataSource dataSource;

    public SchemaMigrationRunner(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * 应用启动后自动执行的增量字段核查流程；若数据库暂时离线则打印警告并跳过，不阻塞主进程启动。
     */
    @Override
    public void run(ApplicationArguments args) {
        try (Connection connection = dataSource.getConnection()) {
            // 1. 补齐工单表：报修现场联系电话
            ensureColumn(connection, "repair_order", "contact_phone",
                    "ALTER TABLE repair_order ADD COLUMN contact_phone VARCHAR(20) DEFAULT NULL COMMENT '报修联系电话' AFTER urgency");
            // 2. 补齐工单表：学生期望维修员上门时段
            ensureColumn(connection, "repair_order", "expected_time_slot",
                    "ALTER TABLE repair_order ADD COLUMN expected_time_slot VARCHAR(50) DEFAULT NULL COMMENT '期望上门时段' AFTER contact_phone");
            // 3. 补齐工单表：最近一次催单时间（用于 6 小时防刷屏冷却计算）
            ensureColumn(connection, "repair_order", "last_remind_time",
                    "ALTER TABLE repair_order ADD COLUMN last_remind_time DATETIME DEFAULT NULL COMMENT '最近催单时间' AFTER expected_time_slot");
            // 4. 补齐附件表：区分报修故障图（REPORT）与维修完工图（RESOLVE）
            ensureColumn(connection, "repair_attachment", "stage",
                    "ALTER TABLE repair_attachment ADD COLUMN stage VARCHAR(20) NOT NULL DEFAULT 'REPORT' COMMENT 'REPORT 报修故障图 / RESOLVE 维修完工图' AFTER uploader_id");
        } catch (Exception ex) {
            log.warn("启动阶段数据库增量字段检查已跳过（数据库可能暂未就绪）: {}", ex.getMessage());
        }
    }

    /**
     * 检查当前数据库中指定表的指定列是否已存在；若不存在则执行非破坏性 ALTER TABLE 补列语句。
     */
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
