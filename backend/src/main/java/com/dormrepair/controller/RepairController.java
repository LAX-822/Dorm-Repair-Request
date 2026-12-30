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
 * 【代码分类】后端接口层（REST Controller）—— 成员 2 负责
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

    @GetMapping("/buildings")
    public ApiResponse<List<DormBuilding>> buildings() {
        return ApiResponse.success(repairService.listBuildings());
    }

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

    @GetMapping("/workers")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<User>> workers(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.listWorkers(principal));
    }

    @GetMapping("/worker-loads")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<Map<String, Object>>> workerLoads(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.listWorkerLoads(principal));
    }

    @GetMapping("/duplicate-check")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<List<Map<String, Object>>> duplicateCheck(@RequestParam Long roomId,
                                                                 @RequestParam(required = false) String category,
                                                                 @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.checkDuplicateOrders(roomId, category, principal));
    }

    @PostMapping
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<RepairOrder> submit(@Valid @RequestBody RepairSubmitRequest request,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("报修提交成功", repairService.submit(request, principal));
    }

    @GetMapping
    public ApiResponse<List<RepairOrder>> list(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.list(principal));
    }

    @GetMapping("/stats")
    public ApiResponse<RepairStats> stats(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.stats(principal));
    }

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

    @GetMapping("/{id}")
    public ApiResponse<RepairOrder> detail(@PathVariable Long id,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.detail(id, principal));
    }

    @GetMapping("/{id}/attachments")
    public ApiResponse<List<RepairAttachmentInfo>> attachments(@PathVariable Long id,
                                                               @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(attachmentService.list(id, principal));
    }

    @PostMapping(value = "/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('STUDENT','WORKER')")
    public ApiResponse<RepairAttachmentInfo> uploadAttachment(@PathVariable Long id,
                                                              @RequestPart("file") MultipartFile file,
                                                              @RequestParam(value = "stage", required = false) String stage,
                                                              @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("图片上传成功", attachmentService.upload(id, file, stage, principal));
    }

    @GetMapping("/{id}/handling")
    public ApiResponse<List<Map<String, Object>>> handling(@PathVariable Long id,
                                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.handling(id, principal));
    }

    @GetMapping("/{id}/evaluation")
    public ApiResponse<Map<String, Object>> evaluation(@PathVariable Long id,
                                                       @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.evaluation(id, principal));
    }

    @PostMapping("/{id}/evaluation")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<Map<String, Object>> evaluate(@PathVariable Long id,
                                                     @Valid @RequestBody RepairEvaluationRequest request,
                                                     @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("评价提交成功",
                repairService.evaluate(id, request.getRating(), request.getComment(), principal));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('STUDENT','ADMIN')")
    public ApiResponse<RepairOrder> cancel(@PathVariable Long id,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("工单已取消", repairService.cancel(id, principal));
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<RepairOrder> assign(@PathVariable Long id,
                                           @Valid @RequestBody RepairAssignRequest request,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("工单分配成功", repairService.assign(id, request, principal));
    }

    @PostMapping("/{id}/handle")
    @PreAuthorize("hasRole('WORKER')")
    public ApiResponse<RepairOrder> handle(@PathVariable Long id,
                                           @Valid @RequestBody RepairHandleRequest request,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("维修处理已记录", repairService.handle(id, request, principal));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('WORKER')")
    public ApiResponse<RepairOrder> reject(@PathVariable Long id,
                                           @Valid @RequestBody RepairRejectRequest request,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("工单已退回待重新派单", repairService.rejectAssignment(id, request.reason(), principal));
    }

    @PostMapping("/{id}/remind")
    @PreAuthorize("hasRole('STUDENT')")
    public ApiResponse<RepairOrder> remind(@PathVariable Long id,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success("已发送催办提醒", repairService.remind(id, principal));
    }
}
