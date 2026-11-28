# EcoGrid P2P — 10-Minute Faculty Demonstration Script (Review 2)

**Branch:** `phase-2`  
**Audience:** University Review 2 Evaluation Panel  
**Total Runtime:** 10 minutes (strictly time-boxed with live commands and verified fallback evidence)

> **Simulation Boundary (State Explicitly During Demo):** Energy transfers (`MATCHED -> TRANSFER -> SETTLED`), simulated INR wallets (`currency: "INR"`, `simulated: true`), and the SHA-256 micro-ledger are **software simulations persisted in PostgreSQL**. No physical electricity grid dispatch, real-money payment rails, or external blockchain network is connected.

---

## Pre-Demo Checklist (2 Minutes Before Evaluation)

```bash
# 1. Confirm PostgreSQL is running locally
pg_isready -h localhost -p 5432

# 2. Start all 7 backend microservices (config-server -> eureka -> gateway -> 4 domain services)
bash scripts/start_services.sh

# 3. Verify all 7 services report UP
for p in 8888 8761 8080 8081 8082 8083 8084; do
  printf ":%s -> %s\n" "$p" "$(curl -s http://localhost:$p/actuator/health)"
done

# 4. Start React frontend (separate terminal)
npm --prefix ecogrid-frontend run dev -- --host 127.0.0.1 --port 5173
```

**Expected Output:** All 7 ports return `{"status":"UP"}` and `http://127.0.0.1:5173` loads the EcoGrid landing page.

---

## Minute 0:00–0:45 — 1. Architecture Overview

- Show the 7-service Spring Boot 3.3.4 / Spring Cloud 2023.0.3 topology + React 18 SPA:
  - `config-server` (`8888`), `eureka-server` (`8761`), `api-gateway` (`8080`), `prosumer-service` (`8081`), `telemetry-service` (`8082`), `matching-service` (`8083`), `settlement-service` (`8084`), `ecogrid-frontend` (`5173`).
- Point evaluators to `docs/phase-2/ARCHITECTURE.md` for the Mermaid architecture diagram and defense-in-depth boundary design.

---

## Minute 0:45–1:30 — 2. Spring Cloud Config Server (`8888`)

```bash
# Unauthenticated request MUST return 401
curl -s -o /dev/null -w "Unauth HTTP: %{http_code}\n" \
  http://localhost:8888/matching-service/default

# Authenticated request returns centralized properties with ZERO secrets
curl -s -u config-client:dev-config-secret-change-me \
  http://localhost:8888/matching-service/default | python3 -m json.tool | head -n 25
```

- **Expected Output:** `Unauth HTTP: 401`; authenticated response returns HTTP `200` with `ecogrid.trade.settling-timeout-seconds=60` and zero passwords/JWT secrets.
- **Fallback:** `docs/phase-2/evidence/config-and-discovery-verification.txt`.

---

## Minute 1:30–2:15 — 3. Eureka Discovery (`8761`) & 4. API Gateway Routing (`8080`)

```bash
# List all registered services in Eureka
curl -s -H "Accept: application/json" http://localhost:8761/eureka/apps | \
  python3 -c "import sys,json; apps=json.load(sys.stdin)['applications']['application']; print([(a['name'], len(a['instance'])) for a in apps])"

# Verify API Gateway actuator lockdown & security headers
curl -s -o /dev/null -w "/actuator/gateway HTTP: %{http_code}\n" http://localhost:8080/actuator/gateway/routes
curl -sI http://localhost:8080/api/matching/listings | grep -iE "x-content-type-options|x-frame-options|cache-control|x-correlation-id"
```

- **Expected Output:** `API-GATEWAY`, `PROSUMER-SERVICE`, `TELEMETRY-SERVICE`, `MATCHING-SERVICE`, `SETTLEMENT-SERVICE` all registered (`1` instance each); `/actuator/gateway/routes` returns `404`; security headers (`nosniff`, `DENY`, `no-store`) and `X-Correlation-Id` are attached.
- **Fallback:** Open `http://localhost:8761` in browser or show `docs/phase-2/evidence/config-and-discovery-verification.txt`.

---

## Minute 2:15–3:30 — 5. JWT Login & Validation, 6. RBAC, & 7. Gateway Bypass Prevention

```bash
# Login as BUYER (exact HS256, iss=ecogrid-prosumer-service, aud=ecogrid-api)
BUYER_TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"buyer@example.com","password":"Password@123"}' | \
  python3 -c "import sys,json; print(json.load(sys.stdin)['token'])")

# Inspect decoded JWT header & payload (no signature exposed)
python3 -c "
import base64, json, sys
h, p, _ = sys.argv[1].split('.')
dec = lambda s: json.loads(base64.urlsafe_b64decode(s + '='*(-len(s)%4)))
print('HEADER:', dec(h))
print('CLAIMS:', {k:v for k,v in dec(p).items() if k in ('iss','aud','sub','role','exp')})
" "$BUYER_TOKEN"

# RBAC check: BUYER calling ADMIN endpoint MUST return 403
curl -s -o /dev/null -w "BUYER -> /api/admin/services/health: %{http_code}\n" \
  -H "Authorization: Bearer $BUYER_TOKEN" http://localhost:8080/api/admin/services/health

# Gateway bypass + identity spoofing check: direct call to 8083 with forged X-Auth-Role: ADMIN MUST return 401
curl -s -o /dev/null -w "Direct spoofed call to 8083: %{http_code}\n" \
  -H "X-Auth-Role: ADMIN" http://localhost:8083/api/matching/trades
```

- **Expected Output:** Header `{"alg":"HS256"}`, claims show `iss="ecogrid-prosumer-service"`, `aud=["ecogrid-api"]`, `role="BUYER"`; admin route returns `403`; direct spoofed service call returns `401`.
- **Fallback:** `docs/phase-2/evidence/e2e-trading-flow.txt`.

---

## Minute 3:30–5:30 — 8. Telemetry, 9. Listing & Matching, 10. Wallet & Settlement, 11. SHA-256 Integrity

Run the automated live API E2E script covering all 4 steps against live PostgreSQL + all 7 services:

```bash
python3 scripts/e2e_trading_flow.py
```

- **What Evaluators See Live:**
  1. Prosumer submits smart-meter telemetry (`POST /api/telemetry/submit`) -> net surplus calculated.
  2. Prosumer publishes sell listing (`POST /api/matching/listings`); Buyer submits buy order (`POST /api/matching/match`) -> trade matched.
  3. Buyer deposits simulated INR (`POST /api/wallet/deposit`), trade moves `MATCHED -> TRANSFER`, settlement debits Buyer and credits Seller (`POST /api/settlement`), transactional outbox updates trade to `SETTLED`.
  4. Cryptographic hash verification (`GET /api/settlement/{id}/verify`) returns `"verified": true` with matching `storedHash` and `recomputedHash`.
  5. Negative RBAC, privilege escalation, and spoofing assertions all pass.
- **Expected Output:** `45/45 checks passed (0 failed)`.
- **Fallback:** `docs/phase-2/evidence/e2e-trading-flow.txt`.

---

## Minute 5:30–7:00 — 12. Multi-Instance Load Balancing (`8083` + `8093`)

```bash
bash scripts/demo_load_balancing.sh
```

- **What Evaluators See Live:** Launches a second `matching-service` instance on port `8093`, waits for Eureka registration, sends 16 requests through `http://localhost:8080`, shows Spring Cloud LoadBalancer (Caffeine cache) round-robin distribution across `8083` and `8093`, then deregisters and stops the replica cleanly.
- **Expected Output:** Balanced distribution (e.g., `8/16` on `8083`, `8/16` on `8093`, `0` failed requests).
- **Fallback:** `docs/phase-2/evidence/load-balancing-demo.txt` (captured `8/16` + `8/16` split).

---

## Minute 7:00–8:00 — 13. Downstream Failure Handling & Automatic Recovery

```bash
# 1. Confirm healthy route (200)
curl -s -o /dev/null -w "Before outage: %{http_code}\n" \
  -H "Authorization: Bearer $BUYER_TOKEN" http://localhost:8080/api/matching/listings

# 2. Stop matching-service cleanly and observe structured Gateway 503
PID=$(lsof -tiTCP:8083 -sTCP:LISTEN | head -n 1); kill "$PID"; sleep 3
curl -s -H "Authorization: Bearer $BUYER_TOKEN" http://localhost:8080/api/matching/listings

# 3. Restart matching-service and verify automatic recovery (200)
bash scripts/start_services.sh
curl -s -o /dev/null -w "After recovery: %{http_code}\n" \
  -H "Authorization: Bearer $BUYER_TOKEN" http://localhost:8080/api/matching/listings
```

- **Expected Output:** `200` -> structured JSON `503 SERVICE_UNAVAILABLE` (zero stack trace leak) -> `200` after recovery.
- **Fallback:** `docs/phase-2/evidence/resilience-recovery.txt`.

---

## Minute 8:00–9:00 — 14. Automated Tests, Contract Tests & JaCoCo Coverage

```bash
# Quick highlight of test & coverage evidence (or run live if time allows)
open coverage-report/target/site/jacoco-aggregate/index.html
```

- Show:
  - `mvn -B clean verify`: **265/265** JUnit 5 + Mockito + AssertJ + MockMvc + PostgreSQL integration tests passing (including **14 Spring Cloud Contract** provider/consumer tests + multi-threaded PostgreSQL wallet/settlement concurrency tests).
  - JaCoCo aggregate HTML report (`coverage-report/target/site/jacoco-aggregate/index.html`): **89.6% aggregate line**, **80.3% aggregate branch**, **89.7% `settlement-service` line**.
  - `.github/workflows/ci.yml`: automated `backend`, `frontend`, and `e2e` (Playwright Chromium) CI jobs with Surefire, JaCoCo, and Playwright artifact uploads.

---

## Minute 9:00–10:00 — 15. Responsive React Frontend Walkthrough Across All 4 Roles (`http://127.0.0.1:5173`)

Walk through all 4 distinct role consoles in Chrome (desktop + mobile drawer `< 1024px` in DevTools, or run `cd ecogrid-frontend && npx playwright test`):

1. **PROSUMER (`prosumer@example.com` / `Password@123`):** `/prosumer/dashboard` -> Telemetry -> Sell Energy -> Wallet.
2. **BUYER (`buyer@example.com` / `Password@123`):** `/buyer/marketplace` -> Active Trades -> Transactions (SHA-256 verify) -> Wallet.
3. **OPERATOR (`operator@example.com` / `Password@123`):** `/operator/operations` -> Live Telemetry -> Alerts -> System Status.
4. **ADMIN (`admin@example.com` / `Password@123`):** `/admin/overview` -> Service Health (live Eureka probe) -> Security Audit Logs -> System Configuration.

- **Fallback:** `docs/phase-2/evidence/playwright-e2e.txt` (6/6 Chromium E2E + PostgreSQL persistence tests).

---

## Post-Demo Cleanup

```bash
bash scripts/stop_services.sh
```
