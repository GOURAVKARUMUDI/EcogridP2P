# EcoGrid P2P — Phase 3 Operations & Reliability Guide

## 1. Service Health & Readiness Endpoints

| Component | Health Check URL | Expected Status |
| --- | --- | --- |
| Reverse Proxy (Prod) | `GET http://<host>/healthz` | `200 ok` |
| API Gateway | `GET http://localhost:8080/actuator/health` | `200 {"status":"UP"}` |
| Admin Fleet Health (ADMIN/OPERATOR) | `GET http://localhost:8080/api/admin/service-health` | `200` (all instances `UP`) |
| Config Server | `GET http://localhost:8888/actuator/health` | `200 {"status":"UP"}` |
| Eureka Server | `GET http://localhost:8761/actuator/health` | `200 {"status":"UP"}` |
| Business Microservices (internal) | `:8081..8084/actuator/health` | `200 {"status":"UP"}` |

## 2. Startup & Readiness Guarantees

- Local Docker startup (`scripts/docker_up.sh`) validates `docker-compose.yml` and runs `docker compose up -d --wait`, honoring `service_healthy` dependencies from PostgreSQL -> Config Server & Eureka -> Business Services -> API Gateway -> Frontend.
- Native script startup (`scripts/start_services.sh`) preserves the Phase 2 Eureka registration + Gateway routing readiness polling loop so transient startup HTTP 503 errors do not occur.

## 3. Structured Logging & Correlation IDs

- Every request entering `api-gateway` receives an `X-Correlation-Id` (or preserves the caller's header) via `CorrelationIdFilter`, propagated into MDC (`%5p [%X{X-Correlation-Id}]`) across downstream services (`CorrelationIdServletFilter`).
- Inspect logs by container:
  ```bash
  docker compose logs -f --tail=100 api-gateway matching-service settlement-service
  ```

## 4. Common Failure Scenarios & Recovery

| Scenario | Symptom | Resolution |
| --- | --- | --- |
| Placeholder `JWT_SECRET` in prod | `api-gateway` exits on boot (`ProductionSecretGuard`) | Set a strong >=32-byte random `JWT_SECRET` in `.env` and restart. |
| Rate limit triggered | `HTTP 429 RATE_LIMIT_EXCEEDED` with `Retry-After` | Wait for window reset or tune `ECOGRID_RATELIMIT_*` properties. |
| Stale optimizer quote | `HTTP 409 STALE_RECOMMENDATION` on `/execute` | Click **Refresh quote** in UI to fetch live listing prices/availability. |
| Single container crash | Healthcheck fails | `restart: unless-stopped` auto-restarts container; inspect `docker logs <name>`. |
