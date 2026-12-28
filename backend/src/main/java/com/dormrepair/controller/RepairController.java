package com.dormrepair.controller;

import com.dormrepair.common.ApiResponse;
import com.dormrepair.dto.RepairAssignRequest;
import com.dormrepair.dto.RepairHandleRequest;
import com.dormrepair.dto.RepairStats;
import com.dormrepair.dto.RepairSubmitRequest;
import com.dormrepair.entity.DormBuilding;
import com.dormrepair.entity.DormRoom;
import com.dormrepair.entity.RepairOrder;
import com.dormrepair.entity.User;
import com.dormrepair.security.UserPrincipal;
import com.dormrepair.service.RepairService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/repairs")
public class RepairController {
    private final RepairService repairService;

    public RepairController(RepairService repairService) {
        this.repairService = repairService;
    }

    @GetMapping("/buildings")
    @PreAuthorize("hasAnyRole('STUDENT','ADMIN')")
    public ApiResponse<List<DormBuilding>> buildings() {
        return ApiResponse.success(repairService.listBuildings());
    }

    @GetMapping("/rooms")
    @PreAuthorize("hasAnyRole('STUDENT','ADMIN')")
    public ApiResponse<List<DormRoom>> rooms(@RequestParam(required = false) Long buildingId) {
        return ApiResponse.success(repairService.listRooms(buildingId));
    }

    @GetMapping("/workers")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<User>> workers(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.listWorkers(principal));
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

    @GetMapping("/{id}")
    public ApiResponse<RepairOrder> detail(@PathVariable Long id,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(repairService.detail(id, principal));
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
}
