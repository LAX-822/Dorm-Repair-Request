package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record UserUpdateRequest(
        @NotBlank @Size(max = 50) String realName,
        @Pattern(regexp = "ADMIN|STUDENT|WORKER", message = "角色无效") String role,
        @Size(max = 20) String phone,
        @Email @Size(max = 100) String email,
        @Min(0) @Max(2) Integer gender,
        @Size(max = 50) String buildingName,
        @Size(max = 20) String roomNo
) { }
