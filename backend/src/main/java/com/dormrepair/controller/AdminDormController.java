package com.dormrepair.controller;

import com.dormrepair.common.BusinessException;
import com.dormrepair.common.ApiResponse;
import com.dormrepair.dto.DormBuildingRequest;
import com.dormrepair.dto.DormRoomRequest;
import com.dormrepair.entity.DormBuilding;
import com.dormrepair.entity.DormRoom;
import com.dormrepair.mapper.RepairMapper;
import com.dormrepair.mapper.UserMapper;
import com.dormrepair.security.UserPrincipal;
import com.dormrepair.service.AuditService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 【代码分类】后端接口层（REST Controller）—— 成员 2 负责
 * 【核心功能】管理员宿舍楼宇与房间主数据管理接口，挂载 /api/admin，强制要求 ADMIN 角色。
 * 提供：楼栋增改与启停（改名同步历史学生档案）、房间增改与启停（校验所属楼栋启用及历史工单引用保护）。
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDormController {
    private final RepairMapper repairMapper;
    private final UserMapper userMapper;
    private final AuditService auditService;

    public AdminDormController(RepairMapper repairMapper, UserMapper userMapper, AuditService auditService) {
        this.repairMapper = repairMapper;
        this.userMapper = userMapper;
        this.auditService = auditService;
    }

    @GetMapping("/buildings")
    public ApiResponse<List<DormBuilding>> buildings() {
        return ApiResponse.success(repairMapper.listAllBuildings());
    }

    @PostMapping("/buildings")
    @Transactional
    public ApiResponse<DormBuilding> createBuilding(@Valid @RequestBody DormBuildingRequest request,
                                                    @AuthenticationPrincipal UserPrincipal principal) {
        String name = request.name().trim();
        if (repairMapper.findBuildingByName(name) != null) {
            throw new BusinessException(409, "楼栋名称已存在");
        }
        DormBuilding building = new DormBuilding();
        building.setName(name);
        building.setDescription(trimToNull(request.description()));
        building.setStatus(normalizeStatus(request.status(), 1));
        repairMapper.insertBuilding(building);
        auditService.record(principal, "BUILDING_CREATE", "BUILDING", building.getId(), null, buildingValues(building));
        return ApiResponse.success("楼栋已创建", repairMapper.findBuilding(building.getId()));
    }

    @PutMapping("/buildings/{id}")
    @Transactional
    public ApiResponse<DormBuilding> updateBuilding(@PathVariable Long id,
                                                    @Valid @RequestBody DormBuildingRequest request,
                                                    @AuthenticationPrincipal UserPrincipal principal) {
        DormBuilding old = repairMapper.findBuilding(id);
        if (old == null) throw new BusinessException(404, "楼栋不存在");
        String oldName = old.getName();
        String newName = request.name().trim();
        DormBuilding sameName = repairMapper.findBuildingByName(newName);
        if (sameName != null && !sameName.getId().equals(id)) {
            throw new BusinessException(409, "楼栋名称已存在");
        }
        Map<String, Object> oldValues = buildingValues(old);
        old.setName(newName);
        old.setDescription(trimToNull(request.description()));
        old.setStatus(normalizeStatus(request.status(), old.getStatus()));
        repairMapper.updateBuilding(old);
        if (!oldName.equals(newName)) {
            userMapper.renameUsersBuildingName(oldName, newName);
        }
        auditService.record(principal, "BUILDING_UPDATE", "BUILDING", id, oldValues, buildingValues(old));
        return ApiResponse.success("楼栋资料已更新", repairMapper.findBuilding(id));
    }

    @PatchMapping("/buildings/{id}/status")
    @Transactional
    public ApiResponse<Void> updateBuildingStatus(@PathVariable Long id,
                                                  @RequestBody Map<String, Object> payload,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        DormBuilding building = repairMapper.findBuilding(id);
        if (building == null) throw new BusinessException(404, "楼栋不存在");
        int status = statusFrom(payload);
        Integer oldStatus = building.getStatus();
        building.setStatus(status);
        repairMapper.updateBuilding(building);
        auditService.record(principal, "BUILDING_STATUS", "BUILDING", id,
                Map.of("status", oldStatus), Map.of("status", status));
        return ApiResponse.success("楼栋状态已更新", null);
    }

    @GetMapping("/rooms")
    public ApiResponse<List<DormRoom>> rooms(@RequestParam(required = false) Long buildingId) {
        return ApiResponse.success(repairMapper.listAllRooms(buildingId));
    }

    @PostMapping("/rooms")
    @Transactional
    public ApiResponse<DormRoom> createRoom(@Valid @RequestBody DormRoomRequest request,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        DormBuilding building = repairMapper.findBuilding(request.buildingId());
        if (building == null || !Integer.valueOf(1).equals(building.getStatus())) {
            throw new BusinessException(400, "请选择启用中的楼栋");
        }
        String roomNo = request.roomNo().trim();
        if (repairMapper.findRoomByBuildingAndNo(request.buildingId(), roomNo) != null) {
            throw new BusinessException(409, "该楼栋下房间号已存在");
        }
        DormRoom room = new DormRoom();
        room.setBuildingId(request.buildingId());
        room.setRoomNo(roomNo);
        room.setFloor(trimToNull(request.floor()));
        room.setStatus(normalizeStatus(request.status(), 1));
        repairMapper.insertRoom(room);
        auditService.record(principal, "ROOM_CREATE", "ROOM", room.getId(), null, roomValues(room));
        return ApiResponse.success("房间已创建", repairMapper.findRoomById(room.getId()));
    }

    @PutMapping("/rooms/{id}")
    @Transactional
    public ApiResponse<DormRoom> updateRoom(@PathVariable Long id,
                                            @Valid @RequestBody DormRoomRequest request,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        DormRoom room = repairMapper.findRoomById(id);
        if (room == null) throw new BusinessException(404, "房间不存在");
        DormBuilding building = repairMapper.findBuilding(request.buildingId());
        if (building == null) throw new BusinessException(400, "目标楼栋不存在");
        int nextStatus = normalizeStatus(request.status(), room.getStatus());
        if ((nextStatus == 1 || !room.getBuildingId().equals(request.buildingId()))
                && !Integer.valueOf(1).equals(building.getStatus())) {
            throw new BusinessException(400, "启用中的房间必须归属启用中的楼栋");
        }
        String roomNo = request.roomNo().trim();
        DormRoom sameRoom = repairMapper.findRoomByBuildingAndNo(request.buildingId(), roomNo);
        if (sameRoom != null && !sameRoom.getId().equals(id)) {
            throw new BusinessException(409, "该楼栋下房间号已存在");
        }
        boolean locationChanged = !room.getBuildingId().equals(request.buildingId())
                || !room.getRoomNo().equals(roomNo);
        if (locationChanged && repairMapper.countOrdersByRoom(id) > 0) {
            throw new BusinessException(400, "该房间已有工单使用，不能修改楼栋或房间号");
        }
        Map<String, Object> oldValues = roomValues(room);
        room.setBuildingId(request.buildingId());
        room.setRoomNo(roomNo);
        room.setFloor(trimToNull(request.floor()));
        room.setStatus(nextStatus);
        repairMapper.updateRoom(room);
        auditService.record(principal, "ROOM_UPDATE", "ROOM", id, oldValues, roomValues(room));
        return ApiResponse.success("房间资料已更新", repairMapper.findRoomById(id));
    }

    @PatchMapping("/rooms/{id}/status")
    @Transactional
    public ApiResponse<Void> updateRoomStatus(@PathVariable Long id,
                                              @RequestBody Map<String, Object> payload,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        DormRoom room = repairMapper.findRoomById(id);
        if (room == null) throw new BusinessException(404, "房间不存在");
        Integer oldStatus = room.getStatus();
        int status = statusFrom(payload);
        if (status == 1) {
            DormBuilding building = repairMapper.findBuilding(room.getBuildingId());
            if (building == null || !Integer.valueOf(1).equals(building.getStatus())) {
                throw new BusinessException(400, "所属楼栋已停用，请先启用楼栋");
            }
        }
        room.setStatus(status);
        repairMapper.updateRoom(room);
        auditService.record(principal, "ROOM_STATUS", "ROOM", id,
                Map.of("status", oldStatus), Map.of("status", status));
        return ApiResponse.success("房间状态已更新", null);
    }

    private int statusFrom(Map<String, Object> payload) {
        Object value = payload.get("status");
        if (value == null) throw new BusinessException(400, "缺少 status 参数");
        try {
            int status = Integer.parseInt(String.valueOf(value));
            if (status == 0 || status == 1) return status;
        } catch (NumberFormatException ignored) {
            throw new BusinessException(400, "状态只能为 0 或 1");
        }
        throw new BusinessException(400, "状态只能为 0 或 1");
    }

    private int normalizeStatus(Integer status, Integer fallback) {
        int value = status == null ? fallback : status;
        if (value != 0 && value != 1) throw new BusinessException(400, "状态只能为 0 或 1");
        return value;
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private Map<String, Object> buildingValues(DormBuilding building) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("name", building.getName());
        values.put("description", building.getDescription());
        values.put("status", building.getStatus());
        return values;
    }

    private Map<String, Object> roomValues(DormRoom room) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("buildingId", room.getBuildingId());
        values.put("roomNo", room.getRoomNo());
        values.put("floor", room.getFloor());
        values.put("status", room.getStatus());
        return values;
    }
}
