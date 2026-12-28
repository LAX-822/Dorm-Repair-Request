package com.dormrepair.service;

import com.dormrepair.common.BusinessException;
import com.dormrepair.dto.RepairAssignRequest;
import com.dormrepair.dto.RepairHandleRequest;
import com.dormrepair.dto.RepairStats;
import com.dormrepair.dto.RepairSubmitRequest;
import com.dormrepair.entity.DormBuilding;
import com.dormrepair.entity.DormRoom;
import com.dormrepair.entity.RepairOrder;
import com.dormrepair.entity.User;
import com.dormrepair.mapper.RepairMapper;
import com.dormrepair.mapper.UserMapper;
import com.dormrepair.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class RepairService {
    private final RepairMapper repairMapper;
    private final UserMapper userMapper;

    public RepairService(RepairMapper repairMapper, UserMapper userMapper) {
        this.repairMapper = repairMapper;
        this.userMapper = userMapper;
    }

    public List<DormBuilding> listBuildings() {
        return repairMapper.listBuildings();
    }

    public List<DormRoom> listRooms(Long buildingId) {
        return repairMapper.listRooms(buildingId);
    }

    public List<User> listWorkers(UserPrincipal principal) {
        requireRole(principal, "ADMIN");
        return repairMapper.listWorkers();
    }

    @Transactional
    public RepairOrder submit(RepairSubmitRequest request, UserPrincipal principal) {
        requireRole(principal, "STUDENT");
        DormRoom room = repairMapper.findRoom(request.getRoomId());
        if (room == null || !request.getBuildingId().equals(room.getBuildingId())) {
            throw new BusinessException(400, "所选宿舍楼与房间不匹配");
        }

        RepairOrder order = new RepairOrder();
        order.setOrderNo("RO" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT));
        order.setStudentId(principal.getId());
        order.setBuildingId(request.getBuildingId());
        order.setRoomId(request.getRoomId());
        order.setTitle(request.getTitle().trim());
        order.setDescription(request.getDescription().trim());
        order.setCategory(request.getCategory().trim());
        order.setUrgency(normalizeUrgency(request.getUrgency()));
        repairMapper.insertOrder(order);
        return repairMapper.findById(order.getId());
    }

    public List<RepairOrder> list(UserPrincipal principal) {
        return switch (principal.getRole()) {
            case "STUDENT" -> repairMapper.listByStudent(principal.getId());
            case "WORKER" -> repairMapper.listByWorker(principal.getId());
            case "ADMIN" -> repairMapper.listAll();
            default -> throw new BusinessException(403, "当前角色不能查看工单");
        };
    }

    public RepairOrder detail(Long orderId, UserPrincipal principal) {
        RepairOrder order = repairMapper.findById(orderId);
        if (order == null) throw new BusinessException(404, "工单不存在");
        boolean allowed = switch (principal.getRole()) {
            case "ADMIN" -> true;
            case "STUDENT" -> principal.getId().equals(order.getStudentId());
            case "WORKER" -> principal.getId().equals(repairMapper.findAssignedWorkerId(orderId));
            default -> false;
        };
        if (!allowed) throw new BusinessException(403, "不能查看该工单");
        return order;
    }

    public RepairStats stats(UserPrincipal principal) {
        RepairStats stats = new RepairStats();
        switch (principal.getRole()) {
            case "ADMIN" -> {
                stats.setTotal(repairMapper.countAll());
                stats.setSubmitted(repairMapper.countAllByStatus("SUBMITTED"));
                stats.setAssigned(repairMapper.countAllByStatus("ASSIGNED"));
                stats.setProcessing(repairMapper.countAllByStatus("PROCESSING"));
                stats.setCompleted(repairMapper.countAllByStatus("COMPLETED"));
            }
            case "STUDENT" -> {
                stats.setTotal(repairMapper.countByStudent(principal.getId()));
                stats.setSubmitted(repairMapper.countByStudentAndStatus(principal.getId(), "SUBMITTED"));
                stats.setAssigned(repairMapper.countByStudentAndStatus(principal.getId(), "ASSIGNED"));
                stats.setProcessing(repairMapper.countByStudentAndStatus(principal.getId(), "PROCESSING"));
                stats.setCompleted(repairMapper.countByStudentAndStatus(principal.getId(), "COMPLETED"));
            }
            case "WORKER" -> {
                stats.setTotal(repairMapper.countByWorker(principal.getId()));
                stats.setSubmitted(repairMapper.countByWorkerAndStatus(principal.getId(), "SUBMITTED"));
                stats.setAssigned(repairMapper.countByWorkerAndStatus(principal.getId(), "ASSIGNED"));
                stats.setProcessing(repairMapper.countByWorkerAndStatus(principal.getId(), "PROCESSING"));
                stats.setCompleted(repairMapper.countByWorkerAndStatus(principal.getId(), "COMPLETED"));
            }
            default -> throw new BusinessException(403, "当前角色不能查看统计");
        }
        return stats;
    }

    @Transactional
    public RepairOrder assign(Long orderId, RepairAssignRequest request, UserPrincipal principal) {
        requireRole(principal, "ADMIN");
        RepairOrder order = repairMapper.findById(orderId);
        if (order == null) throw new BusinessException(404, "工单不存在");
        if (List.of("COMPLETED", "CANCELLED").contains(order.getStatus())) {
            throw new BusinessException(400, "已完成或已取消的工单不能重新分配");
        }
        User worker = userMapper.findById(request.getWorkerId());
        if (worker == null || !"WORKER".equals(worker.getRole()) || Integer.valueOf(1).equals(worker.getStatus()) == false) {
            throw new BusinessException(400, "维修人员无效");
        }
        repairMapper.insertAssignment(orderId, worker.getId(), principal.getId(), request.getRemark());
        repairMapper.updateStatus(orderId, "ASSIGNED");
        return repairMapper.findById(orderId);
    }

    @Transactional
    public RepairOrder handle(Long orderId, RepairHandleRequest request, UserPrincipal principal) {
        requireRole(principal, "WORKER");
        RepairOrder order = repairMapper.findById(orderId);
        if (order == null) throw new BusinessException(404, "工单不存在");
        Long assignedWorkerId = repairMapper.findAssignedWorkerId(orderId);
        if (assignedWorkerId == null || !assignedWorkerId.equals(principal.getId())) {
            throw new BusinessException(403, "该工单未分配给当前维修人员");
        }
        if ("COMPLETED".equals(order.getStatus())) {
            throw new BusinessException(400, "已完成的工单不能再次处理");
        }

        String handleStatus = request.getHandleStatus().trim().toUpperCase(Locale.ROOT);
        if (!List.of("PROCESSING", "COMPLETED").contains(handleStatus)) {
            throw new BusinessException(400, "处理状态只能是 PROCESSING 或 COMPLETED");
        }
        repairMapper.insertHandling(orderId, principal.getId(), handleStatus, request.getHandleResult());
        repairMapper.updateStatus(orderId, handleStatus);
        return repairMapper.findById(orderId);
    }

    private void requireRole(UserPrincipal principal, String role) {
        if (!role.equals(principal.getRole())) {
            throw new BusinessException(403, "没有权限执行该操作");
        }
    }

    private String normalizeUrgency(String urgency) {
        String value = urgency == null ? "NORMAL" : urgency.trim().toUpperCase(Locale.ROOT);
        return List.of("LOW", "NORMAL", "HIGH").contains(value) ? value : "NORMAL";
    }
}
