package com.Abhishek.voucher_engine.repository;

import com.Abhishek.voucher_engine.entity.VoucherPool;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface VoucherPoolRepository extends JpaRepository<VoucherPool, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM VoucherPool p WHERE p.id = :id")
    Optional<VoucherPool> findByIdForUpdate(@Param("id") Long id);
}