package com.Abhishek.voucher_engine.dto;

public record ClaimResponse(
        Long allocationId,
        Long poolId,
        String userId,
        String voucherCode,
        String status
) {}