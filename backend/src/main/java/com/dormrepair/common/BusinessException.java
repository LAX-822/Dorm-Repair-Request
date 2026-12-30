package com.dormrepair.common;

/**
 * 【代码分类】总体架构与公共底座 —— 成员 1（组长）负责
 * 【核心功能】可预期的业务规则校验异常定义。
 * <p>
 * 当服务层检测到非法状态流转、越权访问、参数不满足业务约束或冷却期未到时主动抛出，
 * 由 {@link com.dormrepair.exception.GlobalExceptionHandler} 统一捕获并转换为带对应 HTTP 状态码的 {@link ApiResponse}，
 * 同时触发 {@code @Transactional} 声明式事务自动回滚。
 */
public class BusinessException extends RuntimeException {

    /** 对应的 HTTP 状态码与业务错误码（如 400、401、403、404、409、429、503） */
    private final int status;

    /**
     * 默认按 400（客户端请求/业务校验错误）构造业务异常。
     */
    public BusinessException(String message) {
        this(400, message);
    }

    /**
     * 指定明确状态码与错误提示信息构造业务异常。
     */
    public BusinessException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
