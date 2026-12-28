package com.Abhishek.voucher_engine.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ClaimRequest(
        @NotNull(message = "poolId is required") Long poolId,
        @NotBlank(message = "userId is required") String userId
) {}