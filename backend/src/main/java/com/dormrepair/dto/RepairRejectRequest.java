package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【代码分类】接口层（DTO 请求参数校验）—— 成员 2 负责
 * 【核心功能】维修员申请改派或退回待受理工单的请求参数（校验退回原因非空与长度上限）。
 */
public record RepairRejectRequest(
        @NotBlank(message = "请填写退回或申请改派的原因")
        @Size(max = 500, message = "退回原因不能超过 500 个字符")
        String reason
) {
}
