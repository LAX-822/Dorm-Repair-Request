package com.dormrepair.service;

import com.dormrepair.common.BusinessException;
import com.dormrepair.dto.RepairAssignRequest;
import com.dormrepair.dto.RepairHandleRequest;
import com.dormrepair.dto.RepairSubmitRequest;
import com.dormrepair.entity.DormRoom;
import com.dormrepair.entity.RepairCategory;
import com.dormrepair.entity.RepairOrder;
import com.dormrepair.entity.User;
import com.dormrepair.mapper.RepairMapper;
import com.dormrepair.mapper.UserMapper;
import com.dormrepair.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 【代码分类】后端核心业务与智能服务层（单元测试）—— 成员 3 负责
 * 【核心功能】验证报修提交、五状态工单流转、派单/改派、退回、催单与评价等核心业务规则。
 */
class RepairServiceTest {
    private RepairMapper repairMapper;
    private UserMapper userMapper;
    private NotificationService notificationService;
    private AuditService auditService;
    private RepairService service;

    @BeforeEach
    void setUp() {
        repairMapper = mock(RepairMapper.class);
        userMapper = mock(UserMapper.class);
        notificationService = mock(NotificationService.class);
        auditService = mock(AuditService.class);
        service = new RepairService(repairMapper, userMapper, notificationService, auditService);
    }

    @Test
    void studentCannotSubmitAsWorker() {
        UserPrincipal worker = principal(2L, "WORKER");
        RepairSubmitRequest request = new RepairSubmitRequest();

        BusinessException exception = assertThrows(BusinessException.class, () -> service.submit(request, worker));

        assertEquals(403, exception.getStatus());
        verifyNoInteractions(repairMapper);
    }

    @Test
    void submitRejectsUnknownCategory() {
        UserPrincipal student = principal(2L, "STUDENT");
        RepairSubmitRequest request = submitRequest("不存在的分类");
        DormRoom room = new DormRoom();
        room.setId(1L);
        room.setBuildingId(1L);
        when(repairMapper.findRoom(1L)).thenReturn(room);
        when(repairMapper.findCategoryByName("不存在的分类")).thenReturn(null);

        BusinessException exception = assertThrows(BusinessException.class, () -> service.submit(request, student));

        assertEquals(400, exception.getStatus());
        verify(repairMapper, never()).insertOrder(any(RepairOrder.class));
    }

    @Test
    void submitRejectsDisabledCategory() {
        UserPrincipal student = principal(2L, "STUDENT");
        RepairSubmitRequest request = submitRequest("停用分类");
        DormRoom room = new DormRoom();
        room.setId(1L);
        room.setBuildingId(1L);
        RepairCategory category = category(9L, "停用分类", 0);
        when(repairMapper.findRoom(1L)).thenReturn(room);
        when(repairMapper.findCategoryByName("停用分类")).thenReturn(category);

        BusinessException exception = assertThrows(BusinessException.class, () -> service.submit(request, student));

        assertEquals(400, exception.getStatus());
        verify(repairMapper, never()).insertOrder(any(RepairOrder.class));
    }

    @Test
    void adminCannotAssignCompletedOrder() {
        UserPrincipal admin = principal(1L, "ADMIN");
        RepairOrder completed = order(10L, "COMPLETED");
        when(repairMapper.findById(10L)).thenReturn(completed);
        RepairAssignRequest request = new RepairAssignRequest();
        request.setWorkerId(2L);

        BusinessException exception = assertThrows(BusinessException.class, () -> service.assign(10L, request, admin));

        assertEquals(400, exception.getStatus());
        verify(repairMapper, never()).insertAssignment(anyLong(), anyLong(), anyLong(), anyString());
    }

    @Test
    void adminCannotReassignProcessingOrder() {
        UserPrincipal admin = principal(1L, "ADMIN");
        RepairOrder processing = order(10L, "PROCESSING");
        when(repairMapper.findById(10L)).thenReturn(processing);
        RepairAssignRequest request = new RepairAssignRequest();
        request.setWorkerId(4L);

        BusinessException exception = assertThrows(BusinessException.class, () -> service.assign(10L, request, admin));

        assertEquals(400, exception.getStatus());
        verify(repairMapper, never()).insertAssignment(anyLong(), anyLong(), anyLong(), anyString());
    }

    @Test
    void adminCanRescueProcessingOrderWhenAssignedWorkerWasDisabled() {
        UserPrincipal admin = principal(1L, "ADMIN");
        RepairOrder processing = order(10L, "PROCESSING");
        processing.setOrderNo("RO-RESCUE-1");
        RepairOrder reassigned = order(10L, "ASSIGNED");
        User disabledWorker = new User();
        disabledWorker.setId(4L);
        disabledWorker.setRole("WORKER");
        disabledWorker.setStatus(0);
        User activeWorker = new User();
        activeWorker.setId(5L);
        activeWorker.setRealName("李师傅");
        activeWorker.setRole("WORKER");
        activeWorker.setStatus(1);
        when(repairMapper.findById(10L)).thenReturn(processing, reassigned);
        when(repairMapper.findAssignedWorkerId(10L)).thenReturn(4L);
        when(userMapper.findById(4L)).thenReturn(disabledWorker);
        when(userMapper.findById(5L)).thenReturn(activeWorker);
        RepairAssignRequest request = new RepairAssignRequest();
        request.setWorkerId(5L);

        RepairOrder result = service.assign(10L, request, admin);

        assertEquals("ASSIGNED", result.getStatus());
        verify(repairMapper).insertAssignment(10L, 5L, 1L, null);
        verify(repairMapper).updateStatus(10L, "ASSIGNED");
    }

    @Test
    void completedOrderCannotBeHandledAgain() {
        UserPrincipal worker = principal(2L, "WORKER");
        RepairOrder completed = order(10L, "COMPLETED");
        when(repairMapper.findById(10L)).thenReturn(completed);
        when(repairMapper.findAssignedWorkerId(10L)).thenReturn(2L);
        RepairHandleRequest request = new RepairHandleRequest();
        request.setHandleStatus("PROCESSING");

        BusinessException exception = assertThrows(BusinessException.class, () -> service.handle(10L, request, worker));

        assertEquals(400, exception.getStatus());
    }

    @Test
    void completedHandlingRequiresResult() {
        UserPrincipal worker = principal(2L, "WORKER");
        RepairOrder assigned = order(10L, "ASSIGNED");
        when(repairMapper.findById(10L)).thenReturn(assigned);
        when(repairMapper.findAssignedWorkerId(10L)).thenReturn(2L);
        RepairHandleRequest request = new RepairHandleRequest();
        request.setHandleStatus("COMPLETED");
        request.setHandleResult("   ");

        BusinessException exception = assertThrows(BusinessException.class, () -> service.handle(10L, request, worker));

        assertEquals(400, exception.getStatus());
        verify(repairMapper, never()).insertHandling(anyLong(), anyLong(), anyString(), anyString());
        verify(repairMapper, never()).updateStatus(anyLong(), anyString());
    }

    @Test
    void processingHandlingAllowsEmptyResult() {
        UserPrincipal worker = principal(2L, "WORKER");
        RepairOrder assigned = order(10L, "ASSIGNED");
        RepairOrder processing = order(10L, "PROCESSING");
        when(repairMapper.findById(10L)).thenReturn(assigned, processing);
        when(repairMapper.findAssignedWorkerId(10L)).thenReturn(2L);
        RepairHandleRequest request = new RepairHandleRequest();
        request.setHandleStatus("PROCESSING");
        request.setHandleResult("");

        RepairOrder result = service.handle(10L, request, worker);

        assertEquals("PROCESSING", result.getStatus());
        verify(repairMapper).insertHandling(10L, 2L, "PROCESSING", null);
        verify(repairMapper).updateStatus(10L, "PROCESSING");
    }

    @Test
    void studentCanCancelOwnSubmittedOrder() {
        UserPrincipal student = principal(2L, "STUDENT");
        RepairOrder submitted = order(10L, "SUBMITTED");
        submitted.setStudentId(2L);
        RepairOrder cancelled = order(10L, "CANCELLED");
        cancelled.setStudentId(2L);
        when(repairMapper.findById(10L)).thenReturn(submitted, cancelled);

        RepairOrder result = service.cancel(10L, student);

        assertEquals("CANCELLED", result.getStatus());
        verify(repairMapper).updateStatus(10L, "CANCELLED");
    }

    @Test
    void studentCannotCancelAssignedOrder() {
        UserPrincipal student = principal(2L, "STUDENT");
        RepairOrder assigned = order(10L, "ASSIGNED");
        assigned.setStudentId(2L);
        when(repairMapper.findById(10L)).thenReturn(assigned);

        BusinessException exception = assertThrows(BusinessException.class, () -> service.cancel(10L, student));

        assertEquals(400, exception.getStatus());
        verify(repairMapper, never()).updateStatus(anyLong(), anyString());
    }

    @Test
    void adminCannotCancelCompletedOrder() {
        UserPrincipal admin = principal(1L, "ADMIN");
        when(repairMapper.findById(10L)).thenReturn(order(10L, "COMPLETED"));

        BusinessException exception = assertThrows(BusinessException.class, () -> service.cancel(10L, admin));

        assertEquals(400, exception.getStatus());
        verify(repairMapper, never()).updateStatus(anyLong(), anyString());
    }

    @Test
    void categoryInUseCannotBeDeleted() {
        RepairCategory existing = category(1L, "水电", 1);
        when(repairMapper.findCategoryById(1L)).thenReturn(existing);
        when(repairMapper.countOrdersByCategory("水电")).thenReturn(3L);

        BusinessException exception = assertThrows(BusinessException.class, () -> service.deleteCategory(1L));

        assertEquals(400, exception.getStatus());
        verify(repairMapper, never()).deleteCategory(1L);
    }

    @Test
    void deletingUnusedCategorySucceeds() {
        RepairCategory existing = category(9L, "临时分类", 1);
        when(repairMapper.findCategoryById(9L)).thenReturn(existing);
        when(repairMapper.countOrdersByCategory("临时分类")).thenReturn(0L);

        service.deleteCategory(9L);

        verify(repairMapper).deleteCategory(9L);
    }

    @Test
    void createCategoryRejectsDuplicateName() {
        RepairCategory request = category(null, " 水电 ", 1);
        when(repairMapper.findCategoryByName("水电")).thenReturn(category(1L, "水电", 1));

        BusinessException exception = assertThrows(BusinessException.class, () -> service.createCategory(request));

        assertEquals(409, exception.getStatus());
        verify(repairMapper, never()).insertCategory(any(RepairCategory.class));
    }

    @Test
    void renameCategoryUpdatesHistoricalOrders() {
        RepairCategory existing = category(1L, "水电", 1);
        RepairCategory request = category(null, " 水电维修 ", 1);
        RepairCategory updated = category(1L, "水电维修", 1);
        when(repairMapper.findCategoryById(1L)).thenReturn(existing, updated);
        when(repairMapper.findCategoryByName("水电维修")).thenReturn(existing);

        RepairCategory result = service.updateCategory(1L, request);

        assertEquals("水电维修", result.getName());
        verify(repairMapper).updateCategory(request);
        verify(repairMapper).renameOrdersCategory("水电", "水电维修");
    }

    @Test
    void suggestRepairCategoryAndDescription() {
        var suggestion = service.suggest("宿舍灯不亮", " 走廊灯\n不亮  ");

        assertEquals("水电", suggestion.getCategory());
        assertEquals("走廊灯 不亮。", suggestion.getDescription());
    }

    @Test
    void submitDefaultsContactPhoneFromStudentAndSavesTimeSlot() {
        UserPrincipal student = principal(2L, "STUDENT");
        RepairSubmitRequest request = submitRequest("水电");
        request.setExpectedTimeSlot("工作日 18:30-21:30");
        DormRoom room = new DormRoom();
        room.setId(1L);
        room.setBuildingId(1L);
        User studentEntity = new User();
        studentEntity.setId(2L);
        studentEntity.setPhone("13800001001");
        when(repairMapper.findRoom(1L)).thenReturn(room);
        when(repairMapper.findCategoryByName("水电")).thenReturn(category(1L, "水电", 1));
        when(userMapper.findById(2L)).thenReturn(studentEntity);

        service.submit(request, student);

        org.mockito.ArgumentCaptor<RepairOrder> captor = org.mockito.ArgumentCaptor.forClass(RepairOrder.class);
        verify(repairMapper).insertOrder(captor.capture());
        assertEquals("13800001001", captor.getValue().getContactPhone());
        assertEquals("工作日 18:30-21:30", captor.getValue().getExpectedTimeSlot());
    }

    @Test
    void checkDuplicateOrdersReturnsSanitizedRoomActiveOrders() {
        UserPrincipal student = principal(2L, "STUDENT");
        RepairOrder active = order(8L, "ASSIGNED");
        active.setOrderNo("RO-DUP-001");
        active.setTitle("水龙头滴水");
        active.setCategory("水电");
        when(repairMapper.findActiveOrdersByRoom(1L, "水电")).thenReturn(java.util.List.of(active));

        var list = service.checkDuplicateOrders(1L, "水电", student);

        assertEquals(1, list.size());
        assertEquals("RO-DUP-001", list.get(0).get("orderNo"));
        org.junit.jupiter.api.Assertions.assertFalse(list.get(0).containsKey("studentId"));
    }

    @Test
    void lowRatingEvaluationSendsAlertToAdminsAndWorker() {
        UserPrincipal student = principal(3L, "STUDENT");
        RepairOrder completed = order(10L, "COMPLETED");
        completed.setOrderNo("RO-LOW-1");
        when(repairMapper.findById(10L)).thenReturn(completed);
        when(repairMapper.findEvaluation(10L)).thenReturn(null, java.util.Map.of("rating", 1));
        when(repairMapper.findAssignedWorkerId(10L)).thenReturn(4L);

        service.evaluate(10L, 1, "未彻底修好", student);

        verify(notificationService).notifyUser(
                org.mockito.ArgumentMatchers.eq(4L),
                org.mockito.ArgumentMatchers.eq(10L),
                org.mockito.ArgumentMatchers.eq("REPAIR_EVALUATED"),
                anyString(),
                anyString(),
                org.mockito.ArgumentMatchers.isNull()
        );
        verify(notificationService).notifyRole(
                org.mockito.ArgumentMatchers.eq("ADMIN"),
                org.mockito.ArgumentMatchers.eq(10L),
                org.mockito.ArgumentMatchers.eq("LOW_RATING_ALERT"),
                anyString(),
                anyString(),
                org.mockito.ArgumentMatchers.eq("LOW_RATING:10")
        );
    }

    @Test
    void workerCanRejectAssignedOrderBackToSubmitted() {
        UserPrincipal worker = principal(4L, "WORKER");
        RepairOrder assigned = order(10L, "ASSIGNED");
        assigned.setOrderNo("RO-RET-1");
        RepairOrder returned = order(10L, "SUBMITTED");
        when(repairMapper.findById(10L)).thenReturn(assigned, returned);
        when(repairMapper.findAssignedWorkerId(10L)).thenReturn(4L);

        RepairOrder result = service.rejectAssignment(10L, "需网络专员处理", worker);

        assertEquals("SUBMITTED", result.getStatus());
        verify(repairMapper).insertHandling(10L, 4L, "RETURNED", "申请改派/退回：需网络专员处理");
        verify(repairMapper).deleteAssignment(10L);
        verify(repairMapper).updateStatus(10L, "SUBMITTED");
    }

    @Test
    void studentRemindEnforcesSixHourCooldown() {
        UserPrincipal student = principal(3L, "STUDENT");
        RepairOrder active = order(10L, "ASSIGNED");
        active.setOrderNo("RO-REM-1");
        active.setTitle("灯不亮");
        when(repairMapper.findById(10L)).thenReturn(active);
        when(repairMapper.findAssignedWorkerId(10L)).thenReturn(4L);

        service.remind(10L, student);
        verify(repairMapper).updateLastRemindTime(org.mockito.ArgumentMatchers.eq(10L), any());

        active.setLastRemindTime(java.time.LocalDateTime.now().minusHours(1));
        BusinessException cooldownEx = assertThrows(BusinessException.class, () -> service.remind(10L, student));
        assertEquals(429, cooldownEx.getStatus());
    }

    private RepairOrder order(Long id, String status) {
        RepairOrder order = new RepairOrder();
        order.setId(id);
        order.setStudentId(3L);
        order.setStatus(status);
        return order;
    }

    private RepairCategory category(Long id, String name, Integer status) {
        RepairCategory category = new RepairCategory();
        category.setId(id);
        category.setName(name);
        category.setStatus(status);
        return category;
    }

    private RepairSubmitRequest submitRequest(String category) {
        RepairSubmitRequest request = new RepairSubmitRequest();
        request.setBuildingId(1L);
        request.setRoomId(1L);
        request.setTitle("宿舍灯不亮");
        request.setDescription("开关正常但灯不亮");
        request.setCategory(category);
        request.setUrgency("NORMAL");
        return request;
    }

    private UserPrincipal principal(Long id, String role) {
        User user = new User();
        user.setId(id);
        user.setUsername(role.toLowerCase());
        user.setPassword("password");
        user.setRealName(role);
        user.setRole(role);
        user.setStatus(1);
        return new UserPrincipal(user);
    }
}
