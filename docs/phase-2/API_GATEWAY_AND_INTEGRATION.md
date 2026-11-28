# API Gateway, Load Balancing & Service Integration

## 1. Gateway Routing Table (`api-gateway`)

| Route ID | Predicates | Target (Eureka `lb://`) | Auth Required |
| --- | --- | --- | --- |
| `prosumer-auth-route` | `/api/auth`, `/api/auth/**` | `lb://PROSUMER-SERVICE` | Public (headers stripped) |
| `prosumer-service-route` | `/api/prosumers`, `/api/prosumers/**` | `lb://PROSUMER-SERVICE` | Bearer JWT |
| `telemetry-service-route` | `/api/telemetry`, `/api/telemetry/**` | `lb://TELEMETRY-SERVICE` | Bearer JWT |
| `matching-service-route` | `/api/matching`, `/api/matching/**` | `lb://MATCHING-SERVICE` | Bearer JWT |
| `settlement-service-route` | `/api/settlement`, `/api/settlement/**` | `lb://SETTLEMENT-SERVICE` | Bearer JWT |
| `wallet-route` | `/api/wallet`, `/api/wallet/**` | `lb://SETTLEMENT-SERVICE` | Bearer JWT |
| `*-service-docs` | `/v3/api-docs/{service}` -> `/v3/api-docs` | `lb://{SERVICE}` | Public (OpenAPI aggregation) |
| Local Gateway Controller | `/api/admin/services/health` | Local `AdminHealthController` | Bearer JWT (`ADMIN`/`OPERATOR`) |

## 2. Gateway Hardening (Phase 2)

- **Timeouts & Payload Limits:** `spring.cloud.gateway.httpclient.connect-timeout=3000`, `response-timeout=10s`, `spring.codec.max-in-memory-size=2MB`.
- **Caffeine LoadBalancer Cache:** Added `spring-boot-starter-cache` + `caffeine` across gateway and services (`ttl=10s`, `capacity=256`), eliminating the Spring Cloud LoadBalancer default-cache warning.
- **macOS Netty Native DNS Profile:** Platform-activated Maven profile (`macos-aarch64-netty-dns` / `macos-x86_64-netty-dns`) in `api-gateway/pom.xml` adds `netty-resolver-dns-native-macos` only on macOS without affecting Linux/Docker builds.
- **Structured Gateway Errors (`GlobalErrorWebExceptionHandler`):** Translates unavailable downstream services (`NotFoundException`, `ConnectException`, timeouts) into structured HTTP `503 SERVICE_UNAVAILABLE` JSON envelopes.
- **End-to-End Correlation IDs:** `CorrelationIdFilter` (Gateway) and `CorrelationIdServletFilter` (`matching-service`, `settlement-service`) propagate `X-Correlation-Id` across HTTP headers and SLF4J MDC, including inter-service `RestClient` calls.

## 3. Live 2-Instance Load Balancing Verification

Executed `bash scripts/demo_load_balancing.sh` (full output in [`docs/phase-2/evidence/load-balancing-demo.txt`](evidence/load-balancing-demo.txt)):

- Launched primary `matching-service` (`8083`) and replica `matching-service` (`8093`, `instanceId=matching-service-replica-8093`).
- Both instances registered `UP` in Eureka (`MATCHING-SERVICE`) and appeared `UP` in Gateway `GET /api/admin/services/health` (12ms and 14ms).
- Sent 16 authenticated `GET /api/matching/listings` requests through `http://localhost:8080`.
- **Observed distribution:** **8 requests served by port `8093`** and **8 requests served by port `8083`** (exact 50/50 round-robin).

## 4. Live Downstream Failure & Automatic Recovery

Executed against running stack (full output in [`docs/phase-2/evidence/resilience-recovery.txt`](evidence/resilience-recovery.txt)):

1. Baseline: `GET http://localhost:8080/api/matching/listings` -> **HTTP 200**.
2. Stopped `matching-service` (`8083`): Gateway returned **HTTP 503** (`{"status":503,"error":"SERVICE_UNAVAILABLE","message":"connection timed out after 3000 ms..."}`) — zero fake success responses.
3. Restarted `matching-service` (`8083`): After Eureka re-registration and LB cache refresh, `GET /api/matching/listings` automatically recovered to **HTTP 200**.
