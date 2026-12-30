package com.dormrepair.service;

import com.dormrepair.mapper.RepairMapper;
import org.junit.jupiter.api.Test;
import org.springframework.dao.RecoverableDataAccessException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 【代码分类】后端核心业务与智能服务层（单元测试）—— 成员 3 负责
 * 【核心功能】验证每分钟 SLA 三级超时扫描的幂等去重键构造及数据库异常容错行为。
 */
class SlaNotificationSchedulerTest {

    @Test
    void usesOrderNoAndWorkerScopedDedupePrefix() {
        RepairMapper repairMapper = mock(RepairMapper.class);
        NotificationService notificationService = mock(NotificationService.class);
        SlaNotificationScheduler scheduler = new SlaNotificationScheduler(repairMapper, notificationService);

        when(repairMapper.findOverdueSubmittedOrders(any()))
                .thenReturn(List.of(Map.of("orderId", 1L, "orderNo", "RO-DEMO-0001")));
        when(repairMapper.findOverdueAssignedOrders(any()))
                .thenReturn(List.of(Map.of("orderId", 2L, "orderNo", "RO-DEMO-0002", "workerId", 5L)));
        when(repairMapper.findOverdueProcessingOrders(any()))
                .thenReturn(List.of());

        scheduler.notifyOverdueRepairs();

        verify(notificationService).notifyRole(
                eq("ADMIN"), eq(1L), eq("SLA_UNASSIGNED"), eq("工单派单超时"),
                contains("RO-DEMO-0001"), eq("SLA_UNASSIGNED:1"));
        verify(notificationService).notifyUser(
                eq(5L), eq(2L), eq("SLA_NOT_STARTED"), eq("维修接单超时"),
                contains("RO-DEMO-0002"), eq("SLA_NOT_STARTED:2:5:WORKER"));
        verify(notificationService).notifyRole(
                eq("ADMIN"), eq(2L), eq("SLA_NOT_STARTED"), eq("维修接单超时"),
                contains("RO-DEMO-0002"), eq("SLA_NOT_STARTED:2:5"));
    }

    @Test
    void swallowsDatabaseOfflineExceptionGracefully() {
        RepairMapper repairMapper = mock(RepairMapper.class);
        NotificationService notificationService = mock(NotificationService.class);
        when(repairMapper.findOverdueSubmittedOrders(any()))
                .thenThrow(new RecoverableDataAccessException("Connection refused"));
        SlaNotificationScheduler scheduler = new SlaNotificationScheduler(repairMapper, notificationService);

        assertDoesNotThrow(scheduler::notifyOverdueRepairs);
    }
}
