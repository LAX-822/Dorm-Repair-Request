package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordRecoveryRequest(
        @NotBlank @Size(max = 50) String username,
        @NotBlank @Size(max = 50) String realName,
        @NotBlank @Size(max = 20) String phone
) { }
