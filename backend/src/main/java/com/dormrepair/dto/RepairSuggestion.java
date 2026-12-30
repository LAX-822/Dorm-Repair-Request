package com.dormrepair.dto;

/**
 * 【代码分类】接口层（DTO 响应数据模型）—— 成员 2 负责
 * 【核心功能】AI 智能诊断与离线规则引擎返回的建议结构（建议标题、分类、紧急程度、润色描述与安全排查提示）。
 */
public class RepairSuggestion {
    private String title;
    private String category;
    private String urgency;
    private String description;
    private String troubleshootingTip;
    private String source;
    private String model;

    public RepairSuggestion() {
    }

    public RepairSuggestion(String category, String description) {
        this.category = category;
        this.description = description;
        this.urgency = "NORMAL";
        this.source = "RULE_FALLBACK";
        this.model = "local-rule-engine";
    }

    public RepairSuggestion(String title,
                            String category,
                            String urgency,
                            String description,
                            String troubleshootingTip,
                            String source,
                            String model) {
        this.title = title;
        this.category = category;
        this.urgency = urgency;
        this.description = description;
        this.troubleshootingTip = troubleshootingTip;
        this.source = source;
        this.model = model;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getUrgency() { return urgency; }
    public void setUrgency(String urgency) { this.urgency = urgency; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getTroubleshootingTip() { return troubleshootingTip; }
    public void setTroubleshootingTip(String troubleshootingTip) { this.troubleshootingTip = troubleshootingTip; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
}
