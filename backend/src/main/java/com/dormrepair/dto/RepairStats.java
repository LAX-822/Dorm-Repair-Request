package com.dormrepair.dto;

/**
 * 【代码分类】接口层（DTO 响应数据模型）—— 成员 2 负责
 * 【核心功能】工单六维度统计汇总响应体（总数及待受理/已派单/维修中/已完成/已取消各状态数量）。
 */
public class RepairStats {
    private long total;
    private long submitted;
    private long assigned;
    private long processing;
    private long completed;
    private long cancelled;

    public long getTotal() { return total; }
    public void setTotal(long total) { this.total = total; }
    public long getSubmitted() { return submitted; }
    public void setSubmitted(long submitted) { this.submitted = submitted; }
    public long getAssigned() { return assigned; }
    public void setAssigned(long assigned) { this.assigned = assigned; }
    public long getProcessing() { return processing; }
    public void setProcessing(long processing) { this.processing = processing; }
    public long getCompleted() { return completed; }
    public void setCompleted(long completed) { this.completed = completed; }
    public long getCancelled() { return cancelled; }
    public void setCancelled(long cancelled) { this.cancelled = cancelled; }
}
