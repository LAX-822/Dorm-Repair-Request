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
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class RepairService {
    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {};

    private final RepairMapper repairMapper;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper;

    public RepairService(RepairMapper repairMapper, UserMapper userMapper) {
        this(repairMapper, userMapper, new ObjectMapper());
    }

    @Autowired
    public RepairService(RepairMapper repairMapper, UserMapper userMapper, ObjectMapper objectMapper) {
        this.repairMapper = repairMapper;
        this.userMapper = userMapper;
        this.objectMapper = objectMapper;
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

        List<String> sanitizedImages = sanitizeImageUrls(request.getImageUrls());

        RepairOrder order = new RepairOrder();
        order.setOrderNo("RO" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT));
        order.setStudentId(principal.getId());
        order.setBuildingId(request.getBuildingId());
        order.setRoomId(request.getRoomId());
        order.setTitle(request.getTitle().trim());
        order.setDescription(request.getDescription().trim());
        order.setCategory(categoryName);
        order.setUrgency(normalizeUrgency(request.getUrgency()));
        order.setImages(serializeImages(sanitizedImages));
        repairMapper.insertOrder(order);
        return hydrateOrder(repairMapper.findById(order.getId()));
    }

    public List<RepairOrder> list(UserPrincipal principal) {
        List<RepairOrder> orders = switch (principal.getRole()) {
            case "STUDENT" -> repairMapper.listByStudent(principal.getId());
            case "WORKER" -> repairMapper.listByWorker(principal.getId());
            case "ADMIN" -> repairMapper.listAll();
            default -> throw new BusinessException(403, "当前角色不能查看工单");
        };
        orders.forEach(this::hydrateOrder);
        return orders;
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
        return hydrateOrder(order);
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
        if ("PROCESSING".equals(order.getStatus())) {
            throw new BusinessException(400, "工单正在处理中，不能改派");
        }
        User worker = userMapper.findById(request.getWorkerId());
        if (worker == null || !"WORKER".equals(worker.getRole()) || !Integer.valueOf(1).equals(worker.getStatus())) {
            throw new BusinessException(400, "维修人员无效");
        }
        repairMapper.insertAssignment(orderId, worker.getId(), principal.getId(), trimToNull(request.getRemark()));
        repairMapper.updateStatus(orderId, "ASSIGNED");
        return hydrateOrder(repairMapper.findById(orderId));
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
        return hydrateOrder(repairMapper.findById(orderId));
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
        repairMapper.updateStatus(orderId, "CANCELLED");
        return hydrateOrder(repairMapper.findById(orderId));
    }

    private RepairOrder hydrateOrder(RepairOrder order) {
        if (order == null) {
            return null;
        }
        order.setImageUrls(parseImages(order.getImages()));
        return order;
    }

    private List<String> sanitizeImageUrls(List<String> imageUrls) {
        if (imageUrls == null || imageUrls.isEmpty()) {
            return Collections.emptyList();
        }
        if (imageUrls.size() > 5) {
            throw new BusinessException(400, "最多上传 5 张现场图片");
        }
        return imageUrls.stream()
                .filter(url -> url != null && !url.isBlank())
                .map(String::trim)
                .peek(url -> {
                    if (!url.startsWith("/uploads/") || url.contains("..")) {
                        throw new BusinessException(400, "包含无效的图片路径");
                    }
                })
                .toList();
    }

    private String serializeImages(List<String> imageUrls) {
        if (imageUrls == null || imageUrls.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(imageUrls);
        } catch (Exception ex) {
            throw new BusinessException(500, "图片数据保存失败");
        }
    }

    private List<String> parseImages(String raw) {
        if (raw == null || raw.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(raw, STRING_LIST_TYPE);
        } catch (Exception ex) {
            return Collections.emptyList();
        }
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
