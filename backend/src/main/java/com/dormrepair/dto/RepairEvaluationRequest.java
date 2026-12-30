package com.dormrepair.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 【代码分类】接口层（DTO 请求参数校验）—— 成员 2 负责
 * 【核心功能】学生评价已完成工单的请求参数（校验 1~5 星评分范围与评价内容长度）。
 */
public class RepairEvaluationRequest {

    @NotNull(message = "请选择评分")
    @Min(value = 1, message = "评分必须在 1 到 5 之间")
    @Max(value = 5, message = "评分必须在 1 到 5 之间")
    private Integer rating;

    @Size(max = 500, message = "评价内容不能超过 500 个字符")
    private String comment;

    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
