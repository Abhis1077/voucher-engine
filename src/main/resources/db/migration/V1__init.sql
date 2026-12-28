CREATE TABLE voucher_pools (
                               id BIGSERIAL PRIMARY KEY,
                               name VARCHAR(100) NOT NULL UNIQUE,
                               total_quota INT NOT NULL,
                               remaining_quota INT NOT NULL,
                               version BIGINT NOT NULL DEFAULT 0,
                               created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE allocations (
                             id BIGSERIAL PRIMARY KEY,
                             pool_id BIGINT NOT NULL REFERENCES voucher_pools(id),
                             user_id VARCHAR(64) NOT NULL,
                             idempotency_key VARCHAR(128) NOT NULL UNIQUE,
                             voucher_code VARCHAR(64) NOT NULL UNIQUE,
                             status VARCHAR(20) NOT NULL,
                             created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                             CONSTRAINT uq_pool_user UNIQUE (pool_id, user_id)
);

CREATE TABLE outbox_events (
                               id BIGSERIAL PRIMARY KEY,
                               aggregate_id VARCHAR(64) NOT NULL,
                               event_type VARCHAR(64) NOT NULL,
                               payload TEXT NOT NULL,
                               status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                               created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_outbox_pending ON outbox_events (status, created_at);

-- Seed pool #1 for local testing
INSERT INTO voucher_pools (name, total_quota, remaining_quota)
VALUES ('LAUNCH-PROMO-2026', 100, 100);