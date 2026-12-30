package com.dormrepair.controller;

import com.dormrepair.common.ApiResponse;
import com.dormrepair.dto.RepairAssignRequest;
import com.dormrepair.dto.RepairAttachmentInfo;
import com.dormrepair.dto.RepairEvaluationRequest;
import com.dormrepair.dto.RepairHandleRequest;
import com.dormrepair.dto.RepairRejectRequest;
import com.dormrepair.dto.RepairStats;
import com.dormrepair.dto.RepairSubmitRequest;
import com.dormrepair.dto.RepairSuggestion;
import com.dormrepair.entity.DormBuilding;
import com.dormrepair.entity.DormRoom;
import com.dormrepair.entity.RepairCategory;
import com.dormrepair.entity.RepairOrder;
import com.dormrepair.entity.User;
import com.dormrepair.security.UserPrincipal;
import com.dormrepair.service.RepairService;
import com.dormrepair.service.RepairAttachmentService;
import com.dormrepair.common.BusinessException;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;

import java.util.List;
import java.util.Map;

/**
 * 【代码分类】后端接口层（REST Controller）
 * 【核心功能】报修工单全流程核心 REST 接口，挂载 /api/repairs。
 * 提供：楼栋/房间/分类字典、维修员负载、同寝室防重检测、AI 智能诊断、提交/列表/统计/详情、
 * 双阶段图片上传、处理记录、1~5 星评价、取消、派单/改派、维修处理、退回与 6 小时冷却催单。
 */
@RestController
@RequestMapping("/api/repairs")
public class RepairController {
    private final RepairService repairService;
    private final RepairAttachmentService attachmentService;

    public RepairController(RepairService repairService, RepairAttachmentService attachmentService) {
        this.repairService = repairService;
        this.attachmentService = attachmentService;
    }

    /** 查询启用中的宿舍楼栋列表（公开接口，供学生注册与报修表单联动下拉） */
    @GetMapping("/buildings")
    public ApiResponse<List<DormBuilding>> buildings() {
        return ApiResponse.success(repairService.listBuildings());
    }

    /** 按楼栋 ID 查询启用中的宿舍房间列表（不传 buildingId 时返回全部启用房间） */
    @GetMapping("/rooms")
    public ApiResponse<List<DormRoom>> rooms(@RequestParam(required = false) Long buildingId) {
        return ApiResponse.success(repairService.listRooms(buildingId));
    }

    /**
     * 启用中的报修分类，供学生提交表单、各角色筛选共用。分类由管理员在控制台维护。
     */
    @GetMapping("/categories")
    public ApiResponse<List<RepairCategory>> categories() {
        return ApiResponse.success(repairService.listEnabledCategories());
    }

    /** 查询所有启用中的维修员基础信息，供管理员派单选择 */
    @GetMapping("/workers")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<User>> workers(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.listWorkers(principal));
    }

    /** 查询维修员当前在途工单负载统计，辅助管理员均衡派单 */
    @GetMapping("/worker-loads")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<Map<String, Object>>> workerLoads(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.listWorkerLoads(principal));
    }

    /** 提交报修前检测同寝室是否存在未完结的同类工单，防止室友重复报修 */
    @GetMapping("/duplicate-check")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<List<Map<String, Object>>> duplicateCheck(@RequestParam Long roomId,
                                                                 @RequestParam(required = false) String category,
                                                                 @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.checkDuplicateOrders(roomId, category, principal));
    }

    /** 学生提交新报修工单，初始状态为 SUBMITTED（待受理） */
    @PostMapping
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<RepairOrder> submit(@Valid @RequestBody RepairSubmitRequest request,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("报修提交成功", repairService.submit(request, principal));
    }

    /** 按当前角色数据权限查询工单列表（学生看本人、维修员看名下、管理员看全量） */
    @GetMapping
    public ApiResponse<List<RepairOrder>> list(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.list(principal));
    }

    /** 统计当前角色可见范围内的工单六维度数量（总数及五个状态计数） */
    @GetMapping("/stats")
    public ApiResponse<RepairStats> stats(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.stats(principal));
    }

    /** 调用 AI 智能诊断（不可用时自动降级本地规则引擎），返回推荐分类、紧急度与安全提示 */
    @PostMapping("/suggest")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<RepairSuggestion> suggest(@RequestBody Map<String, Object> payload) {
        String title = payload.get("title") == null ? "" : String.valueOf(payload.get("title"));
        String description = payload.get("description") == null ? "" : String.valueOf(payload.get("description"));
        if (title.isBlank() && description.isBlank()) {
            throw new com.dormrepair.common.BusinessException(400, "请先填写标题或故障描述");
        }
        return ApiResponse.success(repairService.suggest(title, description));
    }

    /** 查询工单详情（强制校验数据归属权，防止越权查看他人报修单） */
    @GetMapping("/{id}")
    public ApiResponse<RepairOrder> detail(@PathVariable Long id,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.detail(id, principal));
    }

    /** 查询工单关联的双阶段图片附件元数据列表（REPORT 报修现场 / RESOLVE 完工留痕） */
    @GetMapping("/{id}/attachments")
    public ApiResponse<List<RepairAttachmentInfo>> attachments(@PathVariable Long id,
                                                               @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(attachmentService.list(id, principal));
    }

    /** 上传工单图片附件：学生上传报修现场图（REPORT），维修员上传完工留痕图（RESOLVE） */
    @PostMapping(value = "/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('STUDENT','WORKER')")
    public ApiResponse<RepairAttachmentInfo> uploadAttachment(@PathVariable Long id,
                                                              @RequestPart("file") MultipartFile file,
                                                              @RequestParam(value = "stage", required = false) String stage,
                                                              @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("图片上传成功", attachmentService.upload(id, file, stage, principal));
    }

    /** 查询工单的处理进度时间线（含开始维修、完工说明与退回留痕记录） */
    @GetMapping("/{id}/handling")
    public ApiResponse<List<Map<String, Object>>> handling(@PathVariable Long id,
                                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.handling(id, principal));
    }

    /** 查询已完成工单的学生评价结果（未评价时 data 为 null） */
    @GetMapping("/{id}/evaluation")
    public ApiResponse<Map<String, Object>> evaluation(@PathVariable Long id,
                                                       @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.evaluation(id, principal));
    }

    /** 学生对已完成工单提交 1~5 星评分与评价（≤2 星自动触发低分预警通知管理员） */
    @PostMapping("/{id}/evaluation")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<Map<String, Object>> evaluate(@PathVariable Long id,
                                                     @Valid @RequestBody RepairEvaluationRequest request,
                                                     @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("评价提交成功",
                repairService.evaluate(id, request.getRating(), request.getComment(), principal));
    }

    /** 取消尚未开始处理的工单（学生可取消本人待受理工单，管理员可取消待受理/已派单工单） */
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('STUDENT','ADMIN')")
    public ApiResponse<RepairOrder> cancel(@PathVariable Long id,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("工单已取消", repairService.cancel(id, principal));
    }

    /** 管理员派单或改派工单给指定维修员（含在途工单防死锁救援改派） */
    @PostMapping("/{id}/assign")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<RepairOrder> assign(@PathVariable Long id,
                                           @Valid @RequestBody RepairAssignRequest request,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("工单分配成功", repairService.assign(id, request, principal));
    }

    /** 维修员更新工单处理状态（PROCESSING 维修中 / COMPLETED 已完工）并记录维修说明 */
    @PostMapping("/{id}/handle")
    @PreAuthorize("hasRole('WORKER')")
    public ApiResponse<RepairOrder> handle(@PathVariable Long id,
                                           @Valid @RequestBody RepairHandleRequest request,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("维修处理已记录", repairService.handle(id, request, principal));
    }

    /** 维修员退回已派单但无法处理的工单，状态回退至 SUBMITTED 并留存 RETURNED 轨迹 */
    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('WORKER')")
    public ApiResponse<RepairOrder> reject(@PathVariable Long id,
                                           @Valid @RequestBody RepairRejectRequest request,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("工单已退回待重新派单", repairService.rejectAssignment(id, request.reason(), principal));
    }

    /** 学生对进行中工单发起催办提醒（内置 6 小时冷却窗口防止频繁催单） */
    @PostMapping("/{id}/remind")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<RepairOrder> remind(@PathVariable Long id,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("已发送催办提醒", repairService.remind(id, principal));
    }
}
