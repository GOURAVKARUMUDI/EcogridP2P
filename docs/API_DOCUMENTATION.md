# EcoGrid P2P — API Documentation

All external APIs are served through the **API Gateway** (unified same-origin `https://ecogrid-p2p-gourav.southindia.cloudapp.azure.com/api/**` via Nginx in `compose.prod.yaml` on Azure, `https://localhost:8443/api/**` locally, or `http://localhost:8080/api/**` in `docker-compose.yml`), with interactive OpenAPI documentation at `/swagger-ui.html`.

## Authentication & Rate Limiting
- **Authentication:** `Authorization: Bearer <HS256 JWT>` required on all `/api/**` endpoints except `/api/auth/register` and `/api/auth/login`.
- **Rate Limits (per IP, 60s window):** Auth `30/min`, Smart Energy Optimizer `60/min`, General API `240/min`. Exceeding quotas returns `HTTP 429 RATE_LIMIT_EXCEEDED` with `Retry-After`, `X-RateLimit-Limit`, and `X-RateLimit-Remaining`.

## Endpoint Inventory

| Service | Method & Endpoint | Authorization | Description |
| --- | --- | --- | --- |
| **Prosumer & Auth** | `POST /api/auth/register`, `POST /api/auth/login` | Public | Self-register `PROSUMER`/`BUYER` or issue HS256 JWT |
| **Prosumer** | `GET/PUT /api/prosumers/**`, `GET /api/prosumers/audit-logs` | Self / `ADMIN` | Profile management, admin user CRUD, security audit trail |
| **Telemetry** | `POST /api/telemetry`, `GET /api/telemetry/**` | Self / `ADMIN`/`OPERATOR` | Smart-meter generation/consumption readings |
| **Matching** | `POST /api/matching/list`, `GET/PUT/DELETE /api/matching/listings/**` | `PROSUMER` / `ADMIN` | Create, browse, reprice, or cancel listings |
| **Matching** | `POST /api/matching/match`, `GET/PATCH /api/matching/trades/**` | `BUYER`/`PROSUMER` / Party | Single-listing clearing & trade lifecycle (`MATCHED` -> `TRANSFER` -> `SETTLING` -> `SETTLED`) |
| **Smart Optimizer (Phase 3)** | `POST /api/matching/recommendations/energy` | `BUYER`/`PROSUMER` (own `buyerId`) or `ADMIN`/`OPERATOR` | Deterministic multi-seller recommendation (`LOWEST_COST`, `BEST_AVAILABILITY`, `BALANCED`) |
| **Smart Optimizer (Phase 3)** | `POST /api/matching/recommendations/execute` | `BUYER`/`PROSUMER` (own `buyerId`) or `ADMIN`/`OPERATOR` | Atomic UUID-locked multi-seller execution (`Idempotency-Key` supported; `409 STALE_RECOMMENDATION` on drift) |
| **Settlement & Wallet** | `POST /api/settlement`, `GET /api/settlement/**`, `GET/POST /api/wallet/**` | Party / Self / `ADMIN`/`OPERATOR` | Simulated INR wallets, SHA-256 settlement ledger, hash verification, outbox delivery |
| **Gateway Admin** | `GET /api/admin/service-health`, `GET /actuator/health` | `ADMIN`/`OPERATOR` / Public | Live Eureka + actuator service health |
