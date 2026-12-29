package com.dormrepair.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 管理员新增用户请求。使用 DTO 校验，避免直接接收任意 Map 造成字段缺失或超长。
 */
public class UserCreateRequest {

    @NotBlank(message = "账号不能为空")
    @Pattern(regexp = "^[A-Za-z0-9._@-]{3,50}$", message = "账号仅支持 3 到 50 位字母、数字及 . _ @ -")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 72, message = "密码长度需为 6 到 72 位")
    private String password;

    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名长度不能超过 50 个字符")
    private String realName;

    @NotBlank(message = "请选择角色")
    @Pattern(regexp = "ADMIN|STUDENT|WORKER", message = "角色无效")
    private String role;

    @Size(max = 20, message = "手机号长度不能超过 20 个字符")
    private String phone;

    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱长度不能超过 100 个字符")
    private String email;

    @Min(value = 0, message = "性别参数无效")
    @Max(value = 2, message = "性别参数无效")
    private Integer gender;

    @Size(max = 50, message = "宿舍楼名称不能超过 50 个字符")
    private String buildingName;

    @Size(max = 20, message = "房间号不能超过 20 个字符")
    private String roomNo;

    @Min(value = 0, message = "账号状态无效")
    @Max(value = 1, message = "账号状态无效")
    private Integer status;

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) {
        this.email = (email == null || email.isBlank()) ? null : email.trim();
    }
    public Integer getGender() { return gender; }
    public void setGender(Integer gender) { this.gender = gender; }
    public String getBuildingName() { return buildingName; }
    public void setBuildingName(String buildingName) { this.buildingName = buildingName; }
    public String getRoomNo() { return roomNo; }
    public void setRoomNo(String roomNo) { this.roomNo = roomNo; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
