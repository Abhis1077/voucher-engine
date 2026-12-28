package com.Abhishek.voucher_engine.service;

import com.Abhishek.voucher_engine.dto.ClaimRequest;
import com.Abhishek.voucher_engine.dto.ClaimResponse;
import com.Abhishek.voucher_engine.entity.Allocation;
import com.Abhishek.voucher_engine.entity.OutboxEvent;
import com.Abhishek.voucher_engine.entity.VoucherPool;
import com.Abhishek.voucher_engine.exception.DuplicateClaimException;
import com.Abhishek.voucher_engine.exception.PoolExhaustedException;
import com.Abhishek.voucher_engine.repository.AllocationRepository;
import com.Abhishek.voucher_engine.repository.OutboxEventRepository;
import com.Abhishek.voucher_engine.repository.VoucherPoolRepository;
import tools.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

@Service
public class AllocationService {

    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(24);

    private final VoucherPoolRepository poolRepository;
    private final AllocationRepository allocationRepository;
    private final OutboxEventRepository outboxRepository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public AllocationService(
            VoucherPoolRepository poolRepository,
            AllocationRepository allocationRepository,
            OutboxEventRepository outboxRepository,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper
    ) {
        this.poolRepository = poolRepository;
        this.allocationRepository = allocationRepository;
        this.outboxRepository = outboxRepository;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ClaimResponse claimVoucher(ClaimRequest request, String idempotencyKey) {
        String redisKey = "idemp:" + idempotencyKey;

        // 1. Fast-path Idempotency check in Redis
        String cachedJson = redisTemplate.opsForValue().get(redisKey);
        if (cachedJson != null) {
            return deserialize(cachedJson);
        }

        // 2. Database Idempotency fallback
        Optional<Allocation> existing = allocationRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            ClaimResponse resp = toResponse(existing.get());
            cacheResponse(redisKey, resp);
            return resp;
        }

        // 3. Enforce 1 voucher per user per pool
        if (allocationRepository.existsByPoolIdAndUserId(request.poolId(), request.userId())) {
            throw new DuplicateClaimException("User already claimed a voucher from this pool.");
        }

        // 4. Acquire Pessimistic Write Lock on the pool row
        VoucherPool pool = poolRepository.findByIdForUpdate(request.poolId())
                .orElseThrow(() -> new IllegalArgumentException("Voucher pool not found: " + request.poolId()));

        if (pool.getRemainingQuota() <= 0) {
            throw new PoolExhaustedException("Voucher pool is exhausted.");
        }

        // 5. Decrement quota & persist allocation
        pool.decrementQuota();
        poolRepository.save(pool);

        String voucherCode = "VCH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Allocation saved = allocationRepository.save(
                new Allocation(pool.getId(), request.userId(), idempotencyKey, voucherCode, "ALLOCATED")
        );

        ClaimResponse response = toResponse(saved);

        // 6. Write Outbox Event in the SAME DB transaction (atomicity guaranteed)
        outboxRepository.save(new OutboxEvent(
                saved.getId().toString(),
                "VOUCHER_ALLOCATED",
                serialize(response)
        ));

        cacheResponse(redisKey, response);
        return response;
    }

    private ClaimResponse toResponse(Allocation a) {
        return new ClaimResponse(a.getId(), a.getPoolId(), a.getUserId(), a.getVoucherCode(), a.getStatus());
    }

    private void cacheResponse(String key, ClaimResponse response) {
        redisTemplate.opsForValue().set(key, serialize(response), IDEMPOTENCY_TTL);
    }

    private String serialize(ClaimResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize response", e);
        }
    }

    private ClaimResponse deserialize(String json) {
        try {
            return objectMapper.readValue(json, ClaimResponse.class);
        } catch (Exception e) {
            throw new RuntimeException("Failed to deserialize cached response", e);
        }
    }
}