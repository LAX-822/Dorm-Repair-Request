package com.dormrepair.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 管理员编辑用户资料与角色请求。
 */
public class UserUpdateRequest {

    @NotBlank(message = "请输入姓名")
    @Size(max = 50, message = "姓名不能超过 50 个字符")
    private String realName;

    @NotBlank(message = "请选择角色")
    @Pattern(regexp = "ADMIN|STUDENT|WORKER", message = "角色无效")
    private String role;

    @Size(max = 20, message = "手机号不能超过 20 个字符")
    private String phone;

    @Size(max = 100, message = "邮箱不能超过 100 个字符")
    private String email;

    @Min(value = 0, message = "性别参数无效")
    @Max(value = 2, message = "性别参数无效")
    private Integer gender;

    @Size(max = 50, message = "宿舍楼不能超过 50 个字符")
    private String buildingName;

    @Size(max = 20, message = "房间号不能超过 20 个字符")
    private String roomNo;

    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public Integer getGender() { return gender; }
    public void setGender(Integer gender) { this.gender = gender; }
    public String getBuildingName() { return buildingName; }
    public void setBuildingName(String buildingName) { this.buildingName = buildingName; }
    public String getRoomNo() { return roomNo; }
    public void setRoomNo(String roomNo) { this.roomNo = roomNo; }
}
