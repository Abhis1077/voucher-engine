package com.Abhishek.voucher_engine.repository;

import com.Abhishek.voucher_engine.entity.Allocation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AllocationRepository extends JpaRepository<Allocation, Long> {
    Optional<Allocation> findByIdempotencyKey(String idempotencyKey);
    boolean existsByPoolIdAndUserId(Long poolId, String userId);
}