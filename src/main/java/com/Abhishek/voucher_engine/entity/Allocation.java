package com.Abhishek.voucher_engine.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "allocations")
public class Allocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pool_id", nullable = false)
    private Long poolId;

    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128)
    private String idempotencyKey;

    @Column(name = "voucher_code", nullable = false, unique = true, length = 64)
    private String voucherCode;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Allocation() {}

    public Allocation(Long poolId, String userId, String idempotencyKey, String voucherCode, String status) {
        this.poolId = poolId;
        this.userId = userId;
        this.idempotencyKey = idempotencyKey;
        this.voucherCode = voucherCode;
        this.status = status;
    }

    public Long getId() { return id; }
    public Long getPoolId() { return poolId; }
    public String getUserId() { return userId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getVoucherCode() { return voucherCode; }
    public String getStatus() { return status; }
}