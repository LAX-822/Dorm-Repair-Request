package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DormBuildingRequest(
        @NotBlank(message = "请输入楼栋名称")
        @Size(max = 50, message = "楼栋名称不能超过 50 个字符")
        String name,
        @Size(max = 200, message = "楼栋说明不能超过 200 个字符")
        String description,
        Integer status
) { }
