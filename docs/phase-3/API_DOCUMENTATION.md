# EcoGrid P2P — Phase 3 API Documentation

All external APIs are routed through **API Gateway** (`:8080` locally, `:80/:443` via Nginx in production) with unified interactive OpenAPI/Swagger UI at `/swagger-ui.html`.

## Authentication & Rate Limits
- **Authentication:** `Authorization: Bearer <HS256 JWT>` required on all `/api/**` routes except `/api/auth/register` and `/api/auth/login`.
- **Rate Limits (per IP, 60s window):** Auth `30/min`, Smart Energy Optimizer `60/min`, General API `240/min`. Exceeding quotas returns `HTTP 429 RATE_LIMIT_EXCEEDED` with `Retry-After`, `X-RateLimit-Limit`, and `X-RateLimit-Remaining`.

## Core Service Endpoints

| Service | Method & Path | Access | Description |
| --- | --- | --- | --- |
| **Prosumer & Auth** | `POST /api/auth/register`, `POST /api/auth/login` | Public | Register `PROSUMER`/`BUYER` or issue HS256 JWT |
| **Prosumer** | `GET/PUT /api/prosumers/**`, `GET /api/prosumers/audit-logs` | Self / `ADMIN` | Profile management, admin user management, security audit trail |
| **Telemetry** | `POST /api/telemetry`, `GET /api/telemetry/**` | Self / `ADMIN`/`OPERATOR` | Smart-meter energy generation/consumption readings |
| **Matching** | `POST /api/matching/list`, `GET/PUT/DELETE /api/matching/listings/**` | `PROSUMER` / `ADMIN` | Publish, browse, reprice, or cancel energy sell listings |
| **Matching** | `POST /api/matching/match`, `GET/PATCH /api/matching/trades/**` | `BUYER`/`PROSUMER` / Party | Single-listing order clearing & trade lifecycle (`MATCHED` -> `TRANSFER` -> `SETTLING` -> `SETTLED`) |
| **Smart Optimizer (NEW)** | `POST /api/matching/recommendations/energy` | `BUYER`/`PROSUMER` (own `buyerId`) or `ADMIN`/`OPERATOR` | Compute deterministic multi-seller recommendation (`LOWEST_COST`, `BEST_AVAILABILITY`, `BALANCED`) |
| **Smart Optimizer (NEW)** | `POST /api/matching/recommendations/execute` | `BUYER`/`PROSUMER` (own `buyerId`) or `ADMIN`/`OPERATOR` | Atomically lock, revalidate, and execute multi-seller allocations (supports `Idempotency-Key`; returns `409 STALE_RECOMMENDATION` if stale) |
| **Settlement & Wallet** | `POST /api/settlement`, `GET /api/settlement/**`, `GET/POST /api/wallet/**` | Party / Self / `ADMIN`/`OPERATOR` | Simulated INR wallets, SHA-256 settlement ledger, hash verification, outbox delivery |
| **Gateway Admin** | `GET /api/admin/service-health`, `GET /actuator/health` | `ADMIN`/`OPERATOR` / Public | Live Eureka + actuator fleet health |
