package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 维修员申请改派 / 退回待受理工单请求。
 */
public record RepairRejectRequest(
        @NotBlank(message = "请填写退回或申请改派的原因")
        @Size(max = 500, message = "退回原因不能超过 500 个字符")
        String reason
) {
}
