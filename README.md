# Voucher Engine

A high-performance, idempotent voucher allocation service built with **Java 21** and **Spring Boot 4.2.1**, designed for transactional integrity under heavy concurrency, atomic rate limiting, and reliable asynchronous event delivery.

## Architecture

```text
Client
  │
  ▼
RateLimitFilter (Redis Lua Token Bucket) ──► 429 Too Many Requests
  │
  ▼
POST /api/v1/vouchers/claim (Idempotency-Key)
  │
  ├─► Redis Idempotency Cache (idemp:<key>) ──► 200 OK (cached response)
  │
  └─► PostgreSQL 16 (@Transactional)
        ├── SELECT ... FOR UPDATE (PESSIMISTIC_WRITE on voucher_pools)
        ├── INSERT INTO allocations (unique constraint)
        └── INSERT INTO outbox_events (status = PENDING)
              │
              ▼ (Scheduled poll every 3s, FOR UPDATE SKIP LOCKED)
        OutboxPublisher ──► Kafka (voucher-allocated)
              │
              ▼
        VoucherEventConsumer (@RetryableTopic, 4 attempts, exp backoff)
              ├── retry-0 (~2s) ─► retry-1 (~4s) ─► retry-2 (~8s)
              └── @DltHandler ──► voucher-allocated-dlt
```

## Tech Stack

- **Language & Framework:** Java 21, Spring Boot 4.2.1, Spring Data JPA, Spring Data Redis, Spring Kafka
- **Database & Migrations:** PostgreSQL 16, Flyway (`V1__init.sql`: `voucher_pools`, `allocations`, `outbox_events`)
- **Caching & Rate Limiting:** Redis (atomic Lua token-bucket script + idempotency key caching)
- **Messaging:** Apache Kafka (Transactional Outbox pattern + non-blocking retries + Dead Letter Topic)
- **Infrastructure:** Docker Compose

## Key Engineering Highlights

- **Zero-Overselling Concurrency Control:** Uses JPA `PESSIMISTIC_WRITE` row-level locks on `voucher_pools` during allocation so concurrent claims serialize safely and cannot drive `remaining_quota` below `0`.
- **Idempotent Requests:** Clients supply an `Idempotency-Key` header. Successful allocations are cached in Redis under `idemp:<key>`, preventing duplicate allocations on retries.
- **Atomic Token-Bucket Rate Limiting:** A Redis Lua script executes token refill and deduction atomically, protecting `/api/v1/vouchers/claim` (default: `capacity: 10`, `refill-rate: 2/sec`).
- **Transactional Outbox Pattern:** Writes the allocation and the `VOUCHER_ALLOCATED` outbox event in the same database transaction. `OutboxPublisher` polls pending rows using `FOR UPDATE SKIP LOCKED`, publishes to Kafka, and marks rows `PUBLISHED`.
- **Resilient Kafka Consumption:** `VoucherEventConsumer` uses `@RetryableTopic` (`attempts = 4`, exponential backoff starting at `2s`, multiplier `2.0`, max `10s`) with `SUFFIX_WITH_INDEX_VALUE` retry topics and a `@DltHandler` routing exhausted messages to `voucher-allocated-dlt`.

## Local Setup

> **Port Note:** The application runs on port **`8081`** to avoid conflicts with local services (such as Oracle `TNSLSNR`) bound to port `8080`.

### 1. Start Infrastructure
Ensure Docker Desktop is running, then start PostgreSQL, Redis, and Kafka:

```bash
docker compose up -d
docker compose ps
```

Verify services are ready:

```bash
docker compose exec postgres pg_isready -U app -d voucher_db
docker compose exec redis redis-cli ping
```

### 2. Run the Application
Run `VoucherEngineApplication` from your IDE or via Maven:

```bash
./mvnw spring-boot:run
```

Flyway will automatically apply schema migrations on startup. Check the health endpoint:

```bash
curl http://localhost:8081/actuator/health
```

Expected response:

```json
{"status":"UP"}
```

## API Reference

### Claim a Voucher

`POST /api/v1/vouchers/claim`

**Headers**
- `Content-Type: application/json`
- `Idempotency-Key: <unique-request-id>`

**Request Body**
```json
{
  "poolId": 1,
  "userId": "user-101"
}
```

**Success Response (`200 OK`)**
```json
{
  "allocationId": 1,
  "poolId": 1,
  "userId": "user-101",
  "voucherCode": "VCH-23839C53",
  "status": "ALLOCATED"
}
```

**Rate Limited Response (`429 Too Many Requests`)**
```json
{
  "status": 429,
  "error": "Too Many Requests",
  "message": "Rate limit exceeded. Try again shortly."
}
```

**Pool Exhausted / Conflict (`409 Conflict`)**
Returned when a voucher pool has no remaining quota.

## Verified Test Results

### 50-Request Concurrency Stress Test
Seeded a dedicated pool (`STRESS-TEST-10`, `id = 2`) with `total_quota = 10` and `remaining_quota = 10`, temporarily raised the rate limit, and sent **50 truly parallel HTTP requests** using a .NET `RunspacePool` with distinct idempotency keys:

| HTTP Status | Count |
| ----------- | ----- |
| `200 OK`    | `10`  |
| `409 Conflict` | `40` |

**Post-Test Database Verification:**
- `voucher_pools` (`id = 2`): `total_quota = 10`, `remaining_quota = 0`
- `allocations` (`pool_id = 2`): `10` rows (zero overselling)
- `outbox_events`: `11` total rows (`1` prior smoke test + `10` stress test), all `PUBLISHED`

### Rate Limiting Verification
Sequential burst test of 15 rapid requests against default limits (`capacity: 10`, `refill-rate: 2/sec`):
- Requests 1–13 returned `200 OK` (including brief token refills during sequential execution)
- Requests 14–15 were rejected with `429 Too Many Requests`

### Kafka Retry & DLT Verification
Triggered a simulated downstream failure payload (`FAIL_TEST_USER`). Confirmed the consumer retried across `voucher-allocated-retry-0`, `voucher-allocated-retry-1`, and `voucher-allocated-retry-2` before `DeadLetterPublishingRecovererFactory` routed the message to `voucher-allocated-dlt` and invoked `@DltHandler`.

## Useful Inspection Commands

```powershell
# Inspect voucher pools
docker compose exec postgres psql -U app -d voucher_db -c "SELECT id, name, total_quota, remaining_quota FROM voucher_pools;"

# Inspect outbox event status counts
docker compose exec postgres psql -U app -d voucher_db -c "SELECT status, COUNT(*) FROM outbox_events GROUP BY status;"

# Check a cached idempotency key in Redis
docker compose exec redis redis-cli GET idemp:req-001
```