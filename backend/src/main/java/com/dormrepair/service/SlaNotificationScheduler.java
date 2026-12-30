package com.dormrepair.service;

import com.dormrepair.mapper.RepairMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 【代码分类】后端核心业务与智能服务层（定时调度）
 * 【核心功能】每分钟自动执行的 SLA 三级超时预警扫描器。
 * 规则：已提交超 2 小时未派单提醒管理员；已派单超 4 小时未开始提醒维修员与管理员；
 * 处理中超 24 小时未完工升级预警；通过 dedupeKey 唯一索引保证同一超时事件绝不重复轰炸。
 */
@Component
public class SlaNotificationScheduler {
    private static final Logger log = LoggerFactory.getLogger(SlaNotificationScheduler.class);

    private final RepairMapper repairMapper;
    private final NotificationService notificationService;

    public SlaNotificationScheduler(RepairMapper repairMapper, NotificationService notificationService) {
        this.repairMapper = repairMapper;
        this.notificationService = notificationService;
    }

    /** 每 60 秒执行一次超时巡检（启动延迟 15 秒）；数据库暂不可用时仅告警跳过，不影响主服务 */
    @Scheduled(fixedDelay = 60_000, initialDelay = 15_000)
    public void notifyOverdueRepairs() {
        try {
            scanOverdueRepairs();
        } catch (DataAccessException ex) {
            log.warn("SLA 超时扫描跳过：数据库暂不可用 ({})", ex.getMostSpecificCause().getMessage());
        }
    }

    /** 执行三级 SLA 超时扫描并通过 dedupeKey 幂等推送站内预警通知 */
    void scanOverdueRepairs() {
        LocalDateTime now = LocalDateTime.now().withNano(0);

        // 一级超时：已提交超过 2 小时仍未派单 -> 提醒所有在职管理员
        for (Map<String, Object> row : repairMapper.findOverdueSubmittedOrders(now.minusHours(2))) {
            Long orderId = number(row, "orderId");
            String label = orderLabel(row, orderId);
            notificationService.notifyRole("ADMIN", orderId, "SLA_UNASSIGNED", "工单派单超时",
                    "工单 " + label + " 已提交超过 2 小时，仍未派单。",
                    "SLA_UNASSIGNED:" + orderId);
        }

        // 二级超时：已派单超过 4 小时仍未开始处理 -> 同步提醒对应维修员与管理员
        for (Map<String, Object> row : repairMapper.findOverdueAssignedOrders(now.minusHours(4))) {
            Long orderId = number(row, "orderId");
            Long workerId = number(row, "workerId");
            String label = orderLabel(row, orderId);
            String prefix = "SLA_NOT_STARTED:" + orderId + ":" + workerId;
            notificationService.notifyUser(workerId, orderId, "SLA_NOT_STARTED", "维修接单超时",
                    "工单 " + label + " 已派单超过 4 小时，尚未开始处理。",
                    prefix + ":WORKER");
            notifyAdmins(orderId, "SLA_NOT_STARTED", "维修接单超时",
                    "工单 " + label + " 已派单超过 4 小时，尚未开始处理。", prefix);
        }

        // 三级超时：维修中超过 24 小时仍未完工 -> 升级提醒维修员与管理员跟进
        for (Map<String, Object> row : repairMapper.findOverdueProcessingOrders(now.minusHours(24))) {
            Long orderId = number(row, "orderId");
            Long workerId = number(row, "workerId");
            String label = orderLabel(row, orderId);
            String prefix = "SLA_PROCESSING:" + orderId + ":" + workerId;
            notificationService.notifyUser(workerId, orderId, "SLA_PROCESSING", "工单处理超时",
                    "工单 " + label + " 已处理中超过 24 小时，请更新进度。",
                    prefix + ":WORKER");
            notifyAdmins(orderId, "SLA_PROCESSING", "工单处理超时",
                    "工单 " + label + " 已处理中超过 24 小时，请关注进度。", prefix);
        }
    }

    private void notifyAdmins(Long orderId, String type, String title, String content, String dedupePrefix) {
        notificationService.notifyRole("ADMIN", orderId, type, title, content, dedupePrefix);
    }

    private String orderLabel(Map<String, Object> values, Long orderId) {
        Object orderNo = values.get("orderNo");
        if (orderNo instanceof String text && !text.isBlank()) {
            return text;
        }
        return "#" + orderId;
    }

    private Long number(Map<String, Object> values, String key) {
        Object value = values.get(key);
        if (value instanceof Number number) return number.longValue();
        throw new IllegalStateException("SLA 查询缺少有效字段: " + key);
    }
}
