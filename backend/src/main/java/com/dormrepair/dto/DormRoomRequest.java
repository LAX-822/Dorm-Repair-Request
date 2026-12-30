package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 【代码分类】接口层（DTO 请求参数校验）—— 成员 2 负责
 * 【核心功能】管理员新增或编辑宿舍房间请求参数（校验所属楼栋、房间号、楼层及启停状态）。
 */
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
