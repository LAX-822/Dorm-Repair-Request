package com.dormrepair.service;

import com.dormrepair.mapper.RepairMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

@Component
public class SlaNotificationScheduler {
    private final RepairMapper repairMapper;
    private final NotificationService notificationService;

    public SlaNotificationScheduler(RepairMapper repairMapper, NotificationService notificationService) {
        this.repairMapper = repairMapper;
        this.notificationService = notificationService;
    }

    @Scheduled(fixedDelay = 60_000)
    public void notifyOverdueRepairs() {
        LocalDateTime now = LocalDateTime.now().withNano(0);

        for (Long orderId : repairMapper.findOverdueSubmittedOrders(now.minusHours(2))) {
            notificationService.notifyRole("ADMIN", orderId, "SLA_UNASSIGNED", "工单派单超时",
                    "工单 #" + orderId + " 已提交超过 2 小时，仍未派单。",
                    "SLA_UNASSIGNED:" + orderId);
        }

        for (Map<String, Object> row : repairMapper.findOverdueAssignedOrders(now.minusHours(4))) {
            Long orderId = number(row, "orderId");
            Long workerId = number(row, "workerId");
            String prefix = "SLA_NOT_STARTED:" + orderId;
            notificationService.notifyUser(workerId, orderId, "SLA_NOT_STARTED", "维修接单超时",
                    "工单 #" + orderId + " 已派单超过 4 小时，尚未开始处理。",
                    prefix + ":" + workerId);
            notifyAdmins(orderId, "SLA_NOT_STARTED", "维修接单超时",
                    "工单 #" + orderId + " 已派单超过 4 小时，尚未开始处理。", prefix);
        }

        for (Map<String, Object> row : repairMapper.findOverdueProcessingOrders(now.minusHours(24))) {
            Long orderId = number(row, "orderId");
            Long workerId = number(row, "workerId");
            String prefix = "SLA_PROCESSING:" + orderId;
            notificationService.notifyUser(workerId, orderId, "SLA_PROCESSING", "工单处理超时",
                    "工单 #" + orderId + " 已处理中超过 24 小时，请更新进度。",
                    prefix + ":" + workerId);
            notifyAdmins(orderId, "SLA_PROCESSING", "工单处理超时",
                    "工单 #" + orderId + " 已处理中超过 24 小时，请关注进度。", prefix);
        }
    }

    private void notifyAdmins(Long orderId, String type, String title, String content, String dedupePrefix) {
        notificationService.notifyRole("ADMIN", orderId, type, title, content, dedupePrefix);
    }

    private Long number(Map<String, Object> values, String key) {
        Object value = values.get(key);
        if (value instanceof Number number) return number.longValue();
        throw new IllegalStateException("SLA 查询缺少有效字段: " + key);
    }
}
