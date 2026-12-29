package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DormRoomRequest(
        @NotNull(message = "请选择所属楼栋")
        Long buildingId,
        @NotBlank(message = "请输入房间号")
        @Size(max = 20, message = "房间号不能超过 20 个字符")
        String roomNo,
        @Size(max = 20, message = "楼层不能超过 20 个字符")
        String floor,
        Integer status
) { }
