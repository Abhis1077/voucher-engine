package com.Abhishek.voucher_engine.controller;

import com.Abhishek.voucher_engine.dto.ClaimRequest;
import com.Abhishek.voucher_engine.dto.ClaimResponse;
import com.Abhishek.voucher_engine.service.AllocationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/vouchers")
public class VoucherController {

    private final AllocationService allocationService;

    public VoucherController(AllocationService allocationService) {
        this.allocationService = allocationService;
    }

    @PostMapping("/claim")
    public ResponseEntity<ClaimResponse> claim(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody ClaimRequest request
    ) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("Idempotency-Key header is required");
        }
        return ResponseEntity.ok(allocationService.claimVoucher(request, idempotencyKey));
    }
}