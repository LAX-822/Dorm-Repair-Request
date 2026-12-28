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

class RepairServiceTest {
    private RepairMapper repairMapper;
    private UserMapper userMapper;
    private RepairService service;

    @BeforeEach
    void setUp() {
        repairMapper = mock(RepairMapper.class);
        userMapper = mock(UserMapper.class);
        service = new RepairService(repairMapper, userMapper);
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
    void submitRejectsInvalidImageUrl() {
        UserPrincipal student = principal(2L, "STUDENT");
        RepairSubmitRequest request = submitRequest("水电");
        request.setImageUrls(java.util.List.of("https://evil.example/a.png"));
        DormRoom room = new DormRoom();
        room.setId(1L);
        room.setBuildingId(1L);
        when(repairMapper.findRoom(1L)).thenReturn(room);
        when(repairMapper.findCategoryByName("水电")).thenReturn(category(1L, "水电", 1));

        BusinessException exception = assertThrows(BusinessException.class, () -> service.submit(request, student));

        assertEquals(400, exception.getStatus());
        verify(repairMapper, never()).insertOrder(any(RepairOrder.class));
    }

    @Test
    void submitRejectsMoreThanFiveImages() {
        UserPrincipal student = principal(2L, "STUDENT");
        RepairSubmitRequest request = submitRequest("水电");
        request.setImageUrls(java.util.List.of(
                "/uploads/202612/1.png", "/uploads/202612/2.png", "/uploads/202612/3.png",
                "/uploads/202612/4.png", "/uploads/202612/5.png", "/uploads/202612/6.png"));
        DormRoom room = new DormRoom();
        room.setId(1L);
        room.setBuildingId(1L);
        when(repairMapper.findRoom(1L)).thenReturn(room);
        when(repairMapper.findCategoryByName("水电")).thenReturn(category(1L, "水电", 1));

        BusinessException exception = assertThrows(BusinessException.class, () -> service.submit(request, student));

        assertEquals(400, exception.getStatus());
        verify(repairMapper, never()).insertOrder(any(RepairOrder.class));
    }

    @Test
    void detailHydratesImageUrlsFromJson() {
        UserPrincipal admin = principal(1L, "ADMIN");
        RepairOrder order = order(20L, "SUBMITTED");
        order.setImages("[\"/uploads/202612/a.png\",\"/uploads/202612/b.jpg\"]");
        when(repairMapper.findById(20L)).thenReturn(order);

        RepairOrder result = service.detail(20L, admin);

        assertEquals(java.util.List.of("/uploads/202612/a.png", "/uploads/202612/b.jpg"), result.getImageUrls());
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
