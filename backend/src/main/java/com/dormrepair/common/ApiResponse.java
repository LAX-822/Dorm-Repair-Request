package com.dormrepair.common;

/**
 * 【代码分类】总体架构与公共底座 —— 成员 1（组长）负责
 * 【核心功能】前后端交互的统一 REST JSON 响应包装体。
 * <p>
 * 设计约定：HTTP 响应状态码与本结构中的业务 {@code code} 保持语义一致，
 * 前端 Axios 响应拦截器（{@code frontend/src/api/http.js}）统一按此结构解包数据或弹出错误提示。
 *
 * @param code    业务状态码（200 表示成功；400 参数/业务规则错误；401 未登录；403 无权限；404 不存在；409 冲突；429 限流；500/503 服务异常）
 * @param message 面向用户可读的中文操作结果或错误提示信息
 * @param data    实际承载的业务数据载荷（失败或无返回值时为 {@code null}）
 */
public record ApiResponse<T>(int code, String message, T data) {

    /**
     * 构造默认提示语（"操作成功"）的成功响应。
     */
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(200, "操作成功", data);
    }

    /**
     * 构造自定义成功提示语的成功响应（例如"报修提交成功"、"登录成功"）。
     */
    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(200, message, data);
    }

    /**
     * 构造异常/失败响应，不包含业务数据载荷。
     */
    public static <T> ApiResponse<T> error(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }
}
