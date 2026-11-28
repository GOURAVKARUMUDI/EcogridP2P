# EcoGrid P2P — Phase 2 Faculty Live Demonstration Guide

This runbook reproduces all 26 demonstration steps cleanly and deterministically.

---

## Prerequisites

- PostgreSQL running on `localhost:5432` with database `ecogrid_p2p` seeded (`supabase/migrations/*.sql` + `supabase/seed.sql`).
- Built JARs: `mvn -B clean package -DskipTests` (or `mvn -B clean verify`).

---

## Step-by-Step Demonstration Procedure (26 Steps)

### Part A — Startup, Config Server, Discovery & Gateway (Steps 1–4)

#### Step 1 — Complete Application Startup

```bash
bash scripts/start_services.sh
npm --prefix ecogrid-frontend run dev
```

Wait until all 7 backend services print `[OK] ... is UP!` and Vite prints `http://localhost:5173`.

#### Step 2 — Config Server Health & Centralized Retrieval

```bash
curl -s http://localhost:8888/actuator/health
# Rejects unauthenticated access (401):
curl -i http://localhost:8888/matching-service/default | head -n 5
# Authenticated retrieval (200, zero secrets):
curl -s -u config-client:dev-config-secret-change-me http://localhost:8888/matching-service/default | python3 -m json.tool
# Prove services actually fetched config at boot:
grep -h "Fetching config from server" logs/*.log
```

#### Step 3 — Eureka Discovery Dashboard

Open `http://localhost:8761` in a browser and confirm all 5 services (`API-GATEWAY`, `PROSUMER-SERVICE`, `TELEMETRY-SERVICE`, `MATCHING-SERVICE`, `SETTLEMENT-SERVICE`) are registered `UP`.

#### Step 4 — API Gateway Routing & Unified Swagger UI

Open `http://localhost:8080/swagger-ui.html` (unified dropdown across all 4 business services) and confirm `curl -i http://localhost:8080/actuator/gateway/routes` returns `404` (locked down).

### Part B — JWT Security & RBAC (Steps 5–8)

#### Step 5 — JWT Generation

```bash
JWT=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"prosumer@example.com","password":"Password@123"}' | python3 -c "import json,sys; print(json.load(sys.stdin)['token'])")
```

#### Step 6 — Successful Protected API Access (Security Headers & Correlation ID)

```bash
curl -i -H "Authorization: Bearer $JWT" http://localhost:8080/api/matching/listings | head -n 15
```

#### Step 7 — Rejection of Missing / Tampered JWT (401)

```bash
curl -s http://localhost:8080/api/matching/listings
curl -s -H "Authorization: Bearer invalid.jwt.token" http://localhost:8080/api/matching/listings
```

#### Step 8 — Rejection of Unauthorized Role (403) & Privilege Escalation (400)

```bash
curl -s -H "Authorization: Bearer $JWT" http://localhost:8080/api/prosumers/admin/audit-logs
curl -s -X POST http://localhost:8080/api/auth/register -H "Content-Type: application/json" \
  -d '{"name":"X","email":"x@example.com","password":"Password@123","gridNodeId":"N1","accountType":"ADMIN"}'
```

### Part C — Actual Live Load Balancing (Step 9)

#### Step 9 — Dual-Instance Load Balancing (`8083` + `8093`)

```bash
bash scripts/demo_load_balancing.sh
```

Observe Eureka registering 2 `MATCHING-SERVICE` instances, Gateway `/api/admin/services/health` showing both `UP`, and an exact **8/16 + 8/16** round-robin split.

### Part D — Complete Energy Trading & Settlement Workflow (Steps 10–19)

#### Steps 10–19 — Interactive UI (`http://localhost:5173`) & Automated 45-Check Verification

```bash
python3 scripts/e2e_trading_flow.py
```

Walk faculty through the browser UI:

- Register/Login **Prosumer** (`prosumer@example.com`) -> submit telemetry (`/prosumer/telemetry`) -> publish listing (`/prosumer/sell`).
- Register/Login **Buyer** (`buyer@example.com`) -> top up simulated INR wallet (`/buyer/wallet`) -> buy energy (`/buyer/marketplace`) -> mark transfer (`/buyer/trades`).
- Switch to **Prosumer** -> settle trade (`/prosumer/settlements`) -> show SHA-256 hash verification, atomic buyer debit == seller credit, duplicate settlement rejection (`409`), and reload persistence in PostgreSQL (`psql -d ecogrid_p2p -c "SELECT trade_id, trade_status FROM trades ORDER BY created_at DESC LIMIT 5;"`).

### Part E — Downstream Outage & Automatic Recovery (Step 20)

#### Step 20 — Failover & Recovery

- Stop `matching-service`: `kill $(lsof -tiTCP:8083 -sTCP:LISTEN)`
- Call `curl -s -H "Authorization: Bearer $JWT" http://localhost:8080/api/matching/listings` -> returns structured `503 SERVICE_UNAVAILABLE`.
- Restart `matching-service`: `nohup java -jar matching-service/target/matching-service-1.0.0.jar > logs/matching-service.log 2>&1 &`, wait ~14s, repeat call -> returns `200 OK`.

### Part F — Automated Tests, Contracts, Coverage, Playwright & CI (Steps 21–26)

#### Steps 21–23 — JUnit 5, AssertJ, Spring Cloud Contract & JaCoCo

```bash
mvn -B clean verify
open coverage-report/target/site/jacoco-aggregate/index.html
```

#### Step 24 — Frontend & Playwright E2E

```bash
npm --prefix ecogrid-frontend test
cd ecogrid-frontend && npx playwright test
```

#### Step 25 — GitHub Repository, Postman & CI

Show `.github/workflows/ci.yml` and import `docs/phase-2/postman/EcoGrid_Phase2.postman_collection.json`.

#### Step 26 — Review 1 Status & Phase 1 Regression Verification

Present `docs/phase-2/REVIEW_1_TASK_TRACEABILITY.md` confirming Criterion 5 is **NOT APPLICABLE — No additional tasks were assigned by faculty during Review 1.** and all Phase 1 functionality remains verified and regression-free.

### Clean Shutdown

```bash
bash scripts/stop_services.sh
```
