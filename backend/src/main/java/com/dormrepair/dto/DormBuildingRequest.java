package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DormBuildingRequest(
        @NotBlank @Size(max = 50) String name,
        @Size(max = 200) String description,
        Integer status
) { }
