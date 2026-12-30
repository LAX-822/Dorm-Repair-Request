package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【代码分类】接口层（DTO 请求参数校验）—— 成员 2 负责
 * 【核心功能】管理员新增或编辑宿舍楼栋请求参数（校验楼栋名称、说明长度及启停状态）。
 */
public record DormBuildingRequest(
        @NotBlank(message = "请输入楼栋名称")
        @Size(max = 50, message = "楼栋名称不能超过 50 个字符")
        String name,
        @Size(max = 200, message = "楼栋说明不能超过 200 个字符")
        String description,
        Integer status
) { }
