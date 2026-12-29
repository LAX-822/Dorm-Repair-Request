package com.dormrepair.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DormRoomRequest(
        @NotNull Long buildingId,
        @NotBlank @Size(max = 20) String roomNo,
        @Size(max = 20) String floor,
        Integer status
) { }
