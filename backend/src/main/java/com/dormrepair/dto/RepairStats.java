package com.dormrepair.dto;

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
