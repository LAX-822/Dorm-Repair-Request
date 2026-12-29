package com.dormrepair.service;

import com.dormrepair.common.BusinessException;
import com.dormrepair.dto.RepairAssignRequest;
import com.dormrepair.dto.RepairHandleRequest;
import com.dormrepair.dto.RepairStats;
import com.dormrepair.dto.RepairSubmitRequest;
import com.dormrepair.dto.RepairSuggestion;
import com.dormrepair.entity.DormBuilding;
import com.dormrepair.entity.DormRoom;
import com.dormrepair.entity.RepairCategory;
import com.dormrepair.entity.RepairOrder;
import com.dormrepair.entity.User;
import com.dormrepair.mapper.RepairMapper;
import com.dormrepair.mapper.UserMapper;
import com.dormrepair.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class RepairService {
    private final RepairMapper repairMapper;
    private final UserMapper userMapper;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public RepairService(RepairMapper repairMapper,
                         UserMapper userMapper,
                         NotificationService notificationService,
                         AuditService auditService) {
        this.repairMapper = repairMapper;
        this.userMapper = userMapper;
        this.notificationService = notificationService;
        this.auditService = auditService;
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

    public List<RepairCategory> listAllCategories() {
        return repairMapper.listCategories();
    }

    public List<RepairCategory> listEnabledCategories() {
        return repairMapper.listEnabledCategories();
    }

    @Transactional
    public RepairCategory createCategory(RepairCategory category) {
        String name = normalizeCategoryName(category.getName());
        if (repairMapper.findCategoryByName(name) != null) {
            throw new BusinessException(409, "分类名称已存在");
        }
        category.setName(name);
        category.setDescription(trimToNull(category.getDescription()));
        category.setStatus(category.getStatus() == null ? 1 : category.getStatus());
        repairMapper.insertCategory(category);
        return repairMapper.findCategoryById(category.getId());
    }

    @Transactional
    public RepairCategory updateCategory(Long id, RepairCategory category) {
        RepairCategory existing = repairMapper.findCategoryById(id);
        if (existing == null) {
            throw new BusinessException(404, "报修分类不存在");
        }
        String name = normalizeCategoryName(category.getName());
        RepairCategory sameName = repairMapper.findCategoryByName(name);
        if (sameName != null && !sameName.getId().equals(id)) {
            throw new BusinessException(409, "分类名称已存在");
        }
        String oldName = existing.getName();
        category.setId(id);
        category.setName(name);
        category.setDescription(trimToNull(category.getDescription()));
        category.setStatus(category.getStatus() == null ? existing.getStatus() : category.getStatus());
        repairMapper.updateCategory(category);
        // repair_order 以分类名称冗余存储，改名时同步历史工单，避免筛选中出现断档
        if (!oldName.equals(name)) {
            repairMapper.renameOrdersCategory(oldName, name);
        }
        return repairMapper.findCategoryById(id);
    }

    @Transactional
    public void deleteCategory(Long id) {
        RepairCategory existing = repairMapper.findCategoryById(id);
        if (existing == null) {
            throw new BusinessException(404, "报修分类不存在");
        }
        long used = repairMapper.countOrdersByCategory(existing.getName());
        if (used > 0) {
            throw new BusinessException(400, "该分类已有 " + used + " 条工单使用，请改为停用而不是删除");
        }
        repairMapper.deleteCategory(id);
    }

    @Transactional
    public RepairOrder submit(RepairSubmitRequest request, UserPrincipal principal) {
        requireRole(principal, "STUDENT");
        DormRoom room = repairMapper.findRoom(request.getRoomId());
        if (room == null || !request.getBuildingId().equals(room.getBuildingId())) {
            throw new BusinessException(400, "所选宿舍楼与房间不匹配");
        }
        String categoryName = request.getCategory().trim();
        RepairCategory category = repairMapper.findCategoryByName(categoryName);
        if (category == null || !Integer.valueOf(1).equals(category.getStatus())) {
            throw new BusinessException(400, "请选择有效的报修分类");
        }

        RepairOrder order = new RepairOrder();
        order.setOrderNo("RO" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT));
        order.setStudentId(principal.getId());
        order.setBuildingId(request.getBuildingId());
        order.setRoomId(request.getRoomId());
        order.setTitle(request.getTitle().trim());
        order.setDescription(request.getDescription().trim());
        order.setCategory(categoryName);
        order.setUrgency(normalizeUrgency(request.getUrgency()));
        repairMapper.insertOrder(order);
        RepairOrder created = repairMapper.findById(order.getId());
        auditService.record(principal, "REPAIR_SUBMIT", "REPAIR_ORDER", order.getId(), null,
                Map.of("orderNo", order.getOrderNo(), "status", "SUBMITTED"));
        notificationService.notifyRole("ADMIN", order.getId(), "NEW_REPAIR", "收到新报修",
                "工单 " + order.getOrderNo() + " 等待管理员派单。", null);
        return created;
    }

    public List<RepairOrder> list(UserPrincipal principal) {
        return switch (principal.getRole()) {
            case "STUDENT" -> repairMapper.listByStudent(principal.getId());
            case "WORKER" -> repairMapper.listByWorker(principal.getId());
            case "ADMIN" -> repairMapper.listAll();
            default -> throw new BusinessException(403, "当前角色不能查看工单");
        };
    }

    public void lockOrder(Long orderId) {
        repairMapper.lockOrderById(orderId);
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
                stats.setCancelled(repairMapper.countAllByStatus("CANCELLED"));
            }
            case "STUDENT" -> {
                stats.setTotal(repairMapper.countByStudent(principal.getId()));
                stats.setSubmitted(repairMapper.countByStudentAndStatus(principal.getId(), "SUBMITTED"));
                stats.setAssigned(repairMapper.countByStudentAndStatus(principal.getId(), "ASSIGNED"));
                stats.setProcessing(repairMapper.countByStudentAndStatus(principal.getId(), "PROCESSING"));
                stats.setCompleted(repairMapper.countByStudentAndStatus(principal.getId(), "COMPLETED"));
                stats.setCancelled(repairMapper.countByStudentAndStatus(principal.getId(), "CANCELLED"));
            }
            case "WORKER" -> {
                stats.setTotal(repairMapper.countByWorker(principal.getId()));
                stats.setSubmitted(repairMapper.countByWorkerAndStatus(principal.getId(), "SUBMITTED"));
                stats.setAssigned(repairMapper.countByWorkerAndStatus(principal.getId(), "ASSIGNED"));
                stats.setProcessing(repairMapper.countByWorkerAndStatus(principal.getId(), "PROCESSING"));
                stats.setCompleted(repairMapper.countByWorkerAndStatus(principal.getId(), "COMPLETED"));
                stats.setCancelled(repairMapper.countByWorkerAndStatus(principal.getId(), "CANCELLED"));
            }
            default -> throw new BusinessException(403, "当前角色不能查看统计");
        }
        return stats;
    }

    public RepairSuggestion suggest(String title, String description) {
        String text = ((title == null ? "" : title) + " " + (description == null ? "" : description))
                .toLowerCase(Locale.ROOT);
        String category;
        if (containsAny(text, "网络", "wifi", "路由", "宽带", "信号", "网口")) {
            category = "网络";
        } else if (containsAny(text, "漏水", "漏电", "断电", "停电", "水管", "水龙头", "插座", "灯", "电")) {
            category = "水电";
        } else if (containsAny(text, "门", "窗", "锁", "把手", "合页")) {
            category = "门窗";
        } else if (containsAny(text, "床", "桌", "椅", "柜", "家具")) {
            category = "家具";
        } else {
            category = "其他";
        }

        String optimized = (description == null ? "" : description)
                .replaceAll("[\\t\\r\\n]+", " ")
                .replaceAll("\\s{2,}", " ")
                .trim();
        if (!optimized.isEmpty() && !optimized.matches(".*[。！？!?]$")) {
            optimized += "。";
        }
        return new RepairSuggestion(category, optimized);
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) return true;
        }
        return false;
    }

    public List<Map<String, Object>> handling(Long orderId, UserPrincipal principal) {
        detail(orderId, principal);
        return repairMapper.listHandling(orderId);
    }

    public Map<String, Object> evaluation(Long orderId, UserPrincipal principal) {
        detail(orderId, principal);
        return repairMapper.findEvaluation(orderId);
    }

    @Transactional
    public Map<String, Object> evaluate(Long orderId, Integer rating, String comment, UserPrincipal principal) {
        requireRole(principal, "STUDENT");
        RepairOrder order = repairMapper.findById(orderId);
        if (order == null) throw new BusinessException(404, "工单不存在");
        if (!principal.getId().equals(order.getStudentId())) throw new BusinessException(403, "只能评价自己的工单");
        if (!"COMPLETED".equals(order.getStatus())) throw new BusinessException(400, "仅已完成工单可以评价");
        if (rating == null || rating < 1 || rating > 5) throw new BusinessException(400, "评分必须在 1 到 5 之间");
        String normalizedComment = comment == null ? null : comment.trim();
        if (normalizedComment != null && normalizedComment.length() > 500) {
            throw new BusinessException(400, "评价内容不能超过 500 个字符");
        }
        if (repairMapper.findEvaluation(orderId) != null) throw new BusinessException(400, "该工单已经评价");
        repairMapper.insertEvaluation(orderId, principal.getId(), rating, normalizedComment);
        auditService.record(principal, "REPAIR_EVALUATE", "REPAIR_ORDER", orderId, null,
                Map.of("rating", rating, "comment", normalizedComment == null ? "" : normalizedComment));
        return repairMapper.findEvaluation(orderId);
    }

    @Transactional
    public RepairOrder assign(Long orderId, RepairAssignRequest request, UserPrincipal principal) {
        requireRole(principal, "ADMIN");
        RepairOrder order = repairMapper.findById(orderId);
        if (order == null) throw new BusinessException(404, "工单不存在");
        if (List.of("COMPLETED", "CANCELLED").contains(order.getStatus())) {
            throw new BusinessException(400, "已完成或已取消的工单不能重新分配");
        }
        Long previousWorkerId = repairMapper.findAssignedWorkerId(orderId);
        if ("PROCESSING".equals(order.getStatus())) {
            User previousWorker = previousWorkerId == null ? null : userMapper.findById(previousWorkerId);
            boolean previousWorkerUnavailable = previousWorker != null
                    && (!"WORKER".equals(previousWorker.getRole()) || !Integer.valueOf(1).equals(previousWorker.getStatus()));
            if (!previousWorkerUnavailable) {
                throw new BusinessException(400, "工单正在处理中，不能改派");
            }
        }
        User worker = userMapper.findById(request.getWorkerId());
        if (worker == null || !"WORKER".equals(worker.getRole()) || !Integer.valueOf(1).equals(worker.getStatus())) {
            throw new BusinessException(400, "维修人员无效");
        }
        repairMapper.insertAssignment(orderId, worker.getId(), principal.getId(), trimToNull(request.getRemark()));
        repairMapper.updateStatus(orderId, "ASSIGNED");
        auditService.record(principal, "REPAIR_ASSIGN", "REPAIR_ORDER", orderId,
                assignmentAuditValues(order.getStatus(), previousWorkerId),
                assignmentAuditValues("ASSIGNED", worker.getId()));
        notificationService.notifyUser(order.getStudentId(), orderId, "REPAIR_ASSIGNED", "报修已派单",
                "工单 " + order.getOrderNo() + " 已分配维修人员 " + worker.getRealName() + "。", null);
        notificationService.notifyUser(worker.getId(), orderId, "NEW_ASSIGNMENT", "收到维修工单",
                "工单 " + order.getOrderNo() + " 已分配给你，请及时处理。", null);
        if (previousWorkerId != null && !previousWorkerId.equals(worker.getId())) {
            notificationService.notifyUser(previousWorkerId, orderId, "REPAIR_REASSIGNED", "工单已改派",
                    "工单 " + order.getOrderNo() + " 已改派给其他维修人员。", null);
        }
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
        if (List.of("COMPLETED", "CANCELLED").contains(order.getStatus())) {
            throw new BusinessException(400, "已完成或已取消的工单不能再次处理");
        }

        String handleStatus = request.getHandleStatus().trim().toUpperCase(Locale.ROOT);
        if (!List.of("PROCESSING", "COMPLETED").contains(handleStatus)) {
            throw new BusinessException(400, "处理状态只能是 PROCESSING 或 COMPLETED");
        }
        String result = request.getHandleResult() == null ? "" : request.getHandleResult().trim();
        if (result.length() > 1000) {
            throw new BusinessException(400, "维修说明不能超过 1000 个字符");
        }
        if ("COMPLETED".equals(handleStatus) && result.isEmpty()) {
            throw new BusinessException(400, "请填写维修说明");
        }
        repairMapper.insertHandling(orderId, principal.getId(), handleStatus, result.isEmpty() ? null : result);
        repairMapper.updateStatus(orderId, handleStatus);
        auditService.record(principal, "REPAIR_HANDLE", "REPAIR_ORDER", orderId,
                Map.of("status", order.getStatus()),
                Map.of("status", handleStatus, "handleResult", result));
        if ("COMPLETED".equals(handleStatus)) {
            notificationService.notifyUser(order.getStudentId(), orderId, "REPAIR_COMPLETED", "维修已完成",
                    "工单 " + order.getOrderNo() + " 已完成，请查看处理结果并评价。", null);
            notificationService.notifyRole("ADMIN", orderId, "REPAIR_COMPLETED", "工单已完成",
                    "工单 " + order.getOrderNo() + " 已由维修人员完成。", null);
        } else {
            notificationService.notifyUser(order.getStudentId(), orderId, "REPAIR_PROCESSING", "维修已开始",
                    "工单 " + order.getOrderNo() + " 已开始处理。", null);
        }
        return repairMapper.findById(orderId);
    }

    /**
     * 取消工单：学生只能取消自己尚未被受理（SUBMITTED）的工单；管理员可取消未完成、未取消的工单。
     */
    @Transactional
    public RepairOrder cancel(Long orderId, UserPrincipal principal) {
        RepairOrder order = repairMapper.findById(orderId);
        if (order == null) throw new BusinessException(404, "工单不存在");
        switch (principal.getRole()) {
            case "STUDENT" -> {
                if (!principal.getId().equals(order.getStudentId())) {
                    throw new BusinessException(403, "只能取消自己的工单");
                }
                if (!"SUBMITTED".equals(order.getStatus())) {
                    throw new BusinessException(400, "工单已被受理，请联系管理员处理");
                }
            }
            case "ADMIN" -> {
                if (List.of("COMPLETED", "CANCELLED").contains(order.getStatus())) {
                    throw new BusinessException(400, "已完成或已取消的工单不能再取消");
                }
            }
            default -> throw new BusinessException(403, "没有权限取消工单");
        }
        Long assignedWorkerId = repairMapper.findAssignedWorkerId(orderId);
        repairMapper.updateStatus(orderId, "CANCELLED");
        auditService.record(principal, "REPAIR_CANCEL", "REPAIR_ORDER", orderId,
                Map.of("status", order.getStatus()), Map.of("status", "CANCELLED"));
        if ("ADMIN".equals(principal.getRole())) {
            notificationService.notifyUser(order.getStudentId(), orderId, "REPAIR_CANCELLED", "工单已取消",
                    "工单 " + order.getOrderNo() + " 已由管理员取消。", null);
            if (assignedWorkerId != null) {
                notificationService.notifyUser(assignedWorkerId, orderId, "REPAIR_CANCELLED", "工单已取消",
                        "工单 " + order.getOrderNo() + " 已取消，无需继续处理。", null);
            }
        } else {
            notificationService.notifyRole("ADMIN", orderId, "REPAIR_CANCELLED", "学生取消了工单",
                    "工单 " + order.getOrderNo() + " 已由学生取消。", null);
        }
        return repairMapper.findById(orderId);
    }

    private Map<String, Object> assignmentAuditValues(String status, Long workerId) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("status", status);
        values.put("workerId", workerId);
        return values;
    }

    private String normalizeCategoryName(String name) {
        String value = name == null ? "" : name.trim();
        if (value.isEmpty()) {
            throw new BusinessException(400, "分类名称不能为空");
        }
        if (value.length() > 30) {
            throw new BusinessException(400, "分类名称不能超过 30 个字符");
        }
        return value;
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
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
