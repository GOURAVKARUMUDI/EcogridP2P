# Centralized Configuration (Spring Cloud Config Server)

## 1. Architecture & Module Design

The dedicated `config-server` module (`config-server/pom.xml`, port `8888`, `@EnableConfigServer`) serves version-controlled, non-sensitive configuration from `config-server/src/main/resources/config-repo/` using the `native` backend (overridable via `CONFIG_REPO_LOCATIONS`).

### Centralized Files (`config-server/src/main/resources/config-repo/`)

- **Shared defaults:** `application.properties` (Eureka heartbeats/fetch intervals, actuator exposure, JPA `open-in-view=false`, Caffeine LoadBalancer cache TTL/capacity, HTTP client timeouts, platform metadata).
- **Environment profiles:** `application-dev.properties`, `application-test.properties`, `application-docker.properties`, `application-cloud.properties`.
- **Service-specific files:** `api-gateway.properties`, `prosumer-service.properties`, `telemetry-service.properties`, `matching-service.properties`, `settlement-service.properties`.

## 2. Security & Secret Separation

- **Zero secrets in `config-repo/`:** `JWT_SECRET`, `DB_PASSWORD`, `INTERNAL_SERVICE_TOKEN`, and `CONFIG_SERVER_PASSWORD` are NEVER stored in the configuration repository; they are injected exclusively via runtime environment variables.
- **HTTP Basic Authentication (`ConfigServerSecurityConfig`):**
  - All config endpoints (`/{app}/{profile}`) require HTTP Basic authentication (`CONFIG_SERVER_USERNAME` / `CONFIG_SERVER_PASSWORD`). Unauthenticated requests return `401 Unauthorized`.
  - `/encrypt` and `/decrypt` are explicitly denied (`403 Forbidden`).
  - Only `/actuator/health` and `/actuator/info` are permitted for readiness probes.
  - **Fail-fast deployment guard:** In `cloud` / `prod` profiles, `ConfigServerSecurityConfig` refuses to start if `CONFIG_SERVER_PASSWORD` still equals the local development default or is shorter than 16 characters.

## 3. Client Integration & Unavailable-Server Behavior

All 5 runtime services (`api-gateway`, `prosumer-service`, `telemetry-service`, `matching-service`, `settlement-service`) include `spring-cloud-starter-config`:

| Mode / Profile | `spring.config.import` | `fail-fast` | Behavior if Config Server Unavailable |
| --- | --- | --- | --- |
| Local Dev & Isolated Tests (`default`) | `optional:configserver:http://localhost:8888` | `false` | Graceful fallback to local `application.properties` so isolated `mvn test` runs without external dependencies. |
| Docker Compose (`docker`) | `configserver:http://config-server:8888` | `true` | Deterministic startup failure; depends on `config-server` (`condition: service_healthy`). |
| Cloud / Prod (`cloud`) | Configured via `CONFIG_SERVER_IMPORT` + strict secret validation | Configurable | No silent fallback to insecure defaults. |

Runtime environment variables and CLI arguments (`--property=value`) take higher precedence than Config Server defaults.

## 4. Proof of Actual Retrieval

1. **Automated Tests (`ConfigServerApplicationTests` + `ConfigServerSecurityConfigTest` — 11/11 passing):**
   - Boots real Config Server on random port, proves 401 without auth, 403 on `/encrypt`, 200 with auth and zero leaked secrets, profile resolution (`docker`/`cloud`), real Spring Cloud Config Client property retrieval, CLI override precedence, `fail-fast=true` rejection on unreachable server, and `optional:` fallback.
2. **Live Runtime Logs (`docs/phase-2/evidence/config-and-discovery-verification.txt`):**
   - Every single running service (`api-gateway`, `prosumer-service`, `telemetry-service`, `matching-service`, `settlement-service`) logged `Fetching config from server at : http://localhost:8888` and `Located environment: name=<service>, profiles=[default]`.
