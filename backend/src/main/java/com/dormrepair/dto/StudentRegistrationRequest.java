package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record StudentRegistrationRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._@-]{3,50}$", message = "账号仅支持 3 到 50 位字母、数字及 . _ @ -") String username,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 50) String realName,
        @Size(max = 20) String phone,
        @Size(max = 50) String buildingName,
        @Size(max = 20) String roomNo
) {
}
