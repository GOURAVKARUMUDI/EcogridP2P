# Microservices, Service Discovery & Configuration

## 1. Service Decomposition & Startup Order

EcoGrid is structured as an 8-module Maven reactor (`config-server`, `eureka-server`, `api-gateway`, `prosumer-service`, `telemetry-service`, `matching-service`, `settlement-service`, and `coverage-report`).

**Zero-Circular-Dependency Startup Order:**

1. **PostgreSQL** (`5432`)
2. **`config-server`** (`8888`) — does not register with Eureka; starts independently.
3. **`eureka-server`** (`8761`) — self-preservation disabled for local/demo eviction responsiveness (`eviction-interval-timer-in-ms=5000`).
4. **Business Microservices** (`8081`–`8084`) and **`api-gateway`** (`8080`) — pull centralized properties from `config-server`, then register with `eureka-server`.

## 2. Dynamic Service Discovery (Eureka)

- All 5 runtime services (`API-GATEWAY`, `PROSUMER-SERVICE`, `TELEMETRY-SERVICE`, `MATCHING-SERVICE`, `SETTLEMENT-SERVICE`) register with Eureka using `eureka.instance.prefer-ip-address=true`, 10s lease renewal, and 5s registry fetch interval (centralized via `config-server`).
- **Gateway routing** resolves exclusively through Eureka (`lb://PROSUMER-SERVICE`, `lb://TELEMETRY-SERVICE`, `lb://MATCHING-SERVICE`, `lb://SETTLEMENT-SERVICE`).
- **Service-to-service communication** uses `@LoadBalanced RestClient.Builder` backed by `JdkClientHttpRequestFactory` (`HTTP_1_1`) with Caffeine-backed Spring Cloud LoadBalancer caching:
  - `settlement-service` -> `http://MATCHING-SERVICE/api/matching/trades/{id}` and `PATCH /api/matching/trades/{id}/status`.
  - `matching-service` -> `http://SETTLEMENT-SERVICE/api/settlement/internal/trade/{tradeId}/status`.

## 3. Health Monitoring & Sanitized Diagnostics

- Every service exposes `/actuator/health` (with liveness/readiness probes) and `/actuator/info`.
- `api-gateway` exposes `GET /api/admin/services/health` (`ADMIN`/`OPERATOR` only), which queries Eureka `DiscoveryClient` and actively pings every registered instance's `/actuator/health` with a 3s timeout, returning real `UP`/`DOWN` status and latency.
- `DatabaseIdentityInfoContributor` across all 4 data services exposes **only** non-sensitive connectivity status (`status: CONNECTED`, `database`, `schema`) on `/actuator/info` — deliberately excluding `db_user`, `serverAddr`, `serverPort`, and `backendPid`.

## 4. Validation & Structured Error Handling

- Every controller validates incoming payloads via Jakarta Bean Validation (`@Valid`) and enforces business-domain invariants in the service layer.
- Unified `ErrorResponse` JSON contract (`timestamp`, `status`, `error`, `message`, `path`) across `api-gateway` (`GlobalErrorWebExceptionHandler`) and all 4 business services (`GlobalExceptionHandler`), handling malformed JSON (400), type mismatches (400), validation errors (400), unauthorized (401), forbidden (403), not found (404), conflicts (409), and service outages (503).

## 5. Verification Evidence

- Live Eureka registration, Config Server retrieval, and sanitized `/actuator/info` captured in [`docs/phase-2/evidence/config-and-discovery-verification.txt`](evidence/config-and-discovery-verification.txt).
- Live 2-instance `MATCHING-SERVICE` (`8083` + `8093`) discovery & load balancing captured in [`docs/phase-2/evidence/load-balancing-demo.txt`](evidence/load-balancing-demo.txt).
