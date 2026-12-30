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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 【代码分类】后端核心业务与智能服务层
 * 【核心功能】报修工单核心生命周期状态机与业务规则引擎。
 * 涵盖：分类管理与改名同步、报修提交与同寝室防重检测、分角色查询统计、AI 智能诊断调度、
 * 1~5 星评价与 ≤2 星低分自动预警、负载均衡派单/改派、PROCESSING 防死锁救援改派、
 * 维修处理留痕、学生/管理员取消、维修员退回（RETURNED）与 6 小时冷却催单。
 */
@Service
public class RepairService {
    private final RepairMapper repairMapper;
    private final UserMapper userMapper;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final LlmAssistantService llmAssistantService;

    public RepairService(RepairMapper repairMapper,
                         UserMapper userMapper,
                         NotificationService notificationService,
                         AuditService auditService) {
        this(repairMapper, userMapper, notificationService, auditService, LlmAssistantService.offlineFallbackOnly());
    }

    @Autowired
    public RepairService(RepairMapper repairMapper,
                         UserMapper userMapper,
                         NotificationService notificationService,
                         AuditService auditService,
                         LlmAssistantService llmAssistantService) {
        this.repairMapper = repairMapper;
        this.userMapper = userMapper;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.llmAssistantService = llmAssistantService != null
                ? llmAssistantService
                : LlmAssistantService.offlineFallbackOnly();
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

    public List<Map<String, Object>> listWorkerLoads(UserPrincipal principal) {
        requireRole(principal, "ADMIN");
        return repairMapper.listWorkerPerformance(true);
    }

    /** 查询同寝室当前未完结的报修单，供前端提交前提示防重复报修 */
    public List<Map<String, Object>> checkDuplicateOrders(Long roomId, String category, UserPrincipal principal) {
        requireRole(principal, "STUDENT");
        if (roomId == null) {
            return List.of();
        }
        return repairMapper.findActiveOrdersByRoom(roomId, trimToNull(category)).stream()
                .map(order -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("orderNo", order.getOrderNo());
                    item.put("title", order.getTitle());
                    item.put("category", order.getCategory());
                    item.put("status", order.getStatus());
                    item.put("createTime", order.getCreateTime());
                    return item;
                })
                .toList();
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

    /**
     * 提交新报修工单：校验楼栋/房间启用状态与分类有效性、生成唯一工单号 RO-yyyyMMdd-xxxx，
     * 写库后发送站内通知给管理员并记录审计日志。
     */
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

        String contactPhone = trimToNull(request.getContactPhone());
        if (contactPhone == null) {
            User student = userMapper.findById(principal.getId());
            if (student != null) {
                contactPhone = trimToNull(student.getPhone());
            }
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
        order.setContactPhone(contactPhone);
        order.setExpectedTimeSlot(trimToNull(request.getExpectedTimeSlot()));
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

    /** 对指定工单加行级悲观锁（SELECT ... FOR UPDATE），防止并发上传/改状态产生竞态 */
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
        List<RepairCategory> enabled = repairMapper.listEnabledCategories();
        List<String> categoryNames = (enabled == null || enabled.isEmpty())
                ? List.of("水电", "家具", "门窗", "网络", "其他")
                : enabled.stream().map(RepairCategory::getName).toList();
        return llmAssistantService.suggest(title, description, categoryNames);
    }

    public List<Map<String, Object>> handling(Long orderId, UserPrincipal principal) {
        detail(orderId, principal);
        return repairMapper.listHandling(orderId);
    }

    public Map<String, Object> evaluation(Long orderId, UserPrincipal principal) {
        detail(orderId, principal);
        return repairMapper.findEvaluation(orderId);
    }

    /**
     * 学生评价已完成工单（1~5 星）：校验归属权与防重复评价；
     * 若评分 ≤ 2 星，自动向管理员推送低分预警通知。
     */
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
        Long assignedWorkerId = repairMapper.findAssignedWorkerId(orderId);
        if (assignedWorkerId != null) {
            notificationService.notifyUser(assignedWorkerId, orderId, "REPAIR_EVALUATED", "收到学生完工评价",
                    "工单 " + order.getOrderNo() + " 收到 " + rating + " 星评价。", null);
        }
        if (rating <= 2) {
            notificationService.notifyRole("ADMIN", orderId, "LOW_RATING_ALERT", "工单低分评价预警",
                    "工单 " + order.getOrderNo() + " 收到 " + rating + " 星低分评价，请及时关注并回访。",
                    "LOW_RATING:" + orderId);
        }
        return repairMapper.findEvaluation(orderId);
    }

    /**
     * 管理员派单或改派：校验目标维修员启用状态，支持 SUBMITTED 首次派单、ASSIGNED 改派
     * 及 PROCESSING 异常在途工单的救援改派，同步释放旧 SLA 去重锁并通知相关人员。
     */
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

    /**
     * 维修员更新处理进度：支持 ASSIGNED -> PROCESSING（开始维修）及 PROCESSING -> COMPLETED（完工），
     * 写入处理流水记录并通知报修学生。
     */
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
    /** 取消尚未开始处理的工单并写入审计记录（已进入维修中或已完结的工单禁止取消） */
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

    /**
     * 维修员申请改派 / 退回：仅针对已分配但尚未开始处理（ASSIGNED）的工单，退回后恢复为 SUBMITTED 等待重新派单。
     */
    /** 维修员退回已派工单：解除当前指派、回退状态至 SUBMITTED、留存 RETURNED 记录并通知管理员重派 */
    @Transactional
    public RepairOrder rejectAssignment(Long orderId, String reason, UserPrincipal principal) {
        requireRole(principal, "WORKER");
        RepairOrder order = repairMapper.findById(orderId);
        if (order == null) throw new BusinessException(404, "工单不存在");
        Long assignedWorkerId = repairMapper.findAssignedWorkerId(orderId);
        if (assignedWorkerId == null || !assignedWorkerId.equals(principal.getId())) {
            throw new BusinessException(403, "该工单未分配给当前维修人员");
        }
        if (!"ASSIGNED".equals(order.getStatus())) {
            throw new BusinessException(400, "仅待开始处理的工单可以申请退回改派");
        }
        String normalizedReason = trimToNull(reason);
        if (normalizedReason == null) {
            throw new BusinessException(400, "请填写退回或申请改派的原因");
        }
        if (normalizedReason.length() > 500) {
            throw new BusinessException(400, "退回原因不能超过 500 个字符");
        }
        repairMapper.insertHandling(orderId, principal.getId(), "RETURNED", "申请改派/退回：" + normalizedReason);
        repairMapper.deleteAssignment(orderId);
        repairMapper.updateStatus(orderId, "SUBMITTED");
        auditService.record(principal, "REPAIR_RETURN", "REPAIR_ORDER", orderId,
                assignmentAuditValues("ASSIGNED", principal.getId()),
                Map.of("status", "SUBMITTED", "reason", normalizedReason));
        notificationService.notifyRole("ADMIN", orderId, "REPAIR_RETURNED", "维修员申请改派",
                "工单 " + order.getOrderNo() + " 被 " + principal.getRealName() + " 退回待派单，原因：" + normalizedReason,
                null);
        notificationService.notifyUser(order.getStudentId(), orderId, "REPAIR_RETURNED", "工单正在重新安排",
                "工单 " + order.getOrderNo() + " 正在由管理员重新调配维修人员。", null);
        return repairMapper.findById(orderId);
    }

    /**
     * 学生一键催单：仅本人未完结工单可催办，每 6 小时最多催办一次。
     */
    /** 学生催办工单：校验 6 小时冷却窗口，冷却通过后更新催单时间并定向提醒当前责任人 */
    @Transactional
    public RepairOrder remind(Long orderId, UserPrincipal principal) {
        requireRole(principal, "STUDENT");
        RepairOrder order = repairMapper.findById(orderId);
        if (order == null) throw new BusinessException(404, "工单不存在");
        if (!principal.getId().equals(order.getStudentId())) {
            throw new BusinessException(403, "只能催办自己的工单");
        }
        if (!List.of("SUBMITTED", "ASSIGNED", "PROCESSING").contains(order.getStatus())) {
            throw new BusinessException(400, "仅未完结工单可以催办");
        }
        LocalDateTime now = LocalDateTime.now().withNano(0);
        if (order.getLastRemindTime() != null && order.getLastRemindTime().plusHours(6).isAfter(now)) {
            long remainingMinutes = Math.max(1, Duration.between(now, order.getLastRemindTime().plusHours(6)).toMinutes());
            throw new BusinessException(429, "该工单近期已催办过，请 " + remainingMinutes + " 分钟后再试");
        }
        repairMapper.updateLastRemindTime(orderId, now);
        auditService.record(principal, "REPAIR_REMIND", "REPAIR_ORDER", orderId, null,
                Map.of("status", order.getStatus(), "remindedAt", now.toString()));
        if ("SUBMITTED".equals(order.getStatus())) {
            notificationService.notifyRole("ADMIN", orderId, "REPAIR_REMIND", "收到学生催办提醒",
                    "学生催办工单 " + order.getOrderNo() + "（" + order.getTitle() + "），请尽快派单。", null);
        } else {
            Long workerId = repairMapper.findAssignedWorkerId(orderId);
            if (workerId != null) {
                notificationService.notifyUser(workerId, orderId, "REPAIR_REMIND", "收到学生催办提醒",
                        "学生催办工单 " + order.getOrderNo() + "（" + order.getTitle() + "），请尽快跟进处理。", null);
            }
            notificationService.notifyRole("ADMIN", orderId, "REPAIR_REMIND", "收到学生催办提醒",
                    "学生催办工单 " + order.getOrderNo() + "，请关注处理进度。", null);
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
