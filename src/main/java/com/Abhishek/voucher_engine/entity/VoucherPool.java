package com.Abhishek.voucher_engine.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "voucher_pools")
public class VoucherPool {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(name = "total_quota", nullable = false)
    private int totalQuota;

    @Column(name = "remaining_quota", nullable = false)
    private int remainingQuota;

    @Version
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public VoucherPool() {}

    public Long getId() { return id; }
    public String getName() { return name; }
    public int getTotalQuota() { return totalQuota; }
    public int getRemainingQuota() { return remainingQuota; }
    public void decrementQuota() { this.remainingQuota -= 1; }
}