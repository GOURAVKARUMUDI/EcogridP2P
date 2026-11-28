# Phase 2 Security & Dependency Audit

**Audit Date:** 2026-11-28  
**Branch:** `phase-2`

---

## 1. Application Security Remediation & Verification Summary

| Control / Finding | Severity | Remediation / Implementation | Automated & Live Verification | Status |
| --- | --- | --- | --- | --- |
| Exact JWT algorithm enforcement | High | `JwtService` signs explicitly with `Jwts.SIG.HS256`; `JwtValidator` (`api-gateway`), `JwtService` (`prosumer-service`), and all 3 `JwtAuthorizationFilter` classes (`telemetry`, `matching`, `settlement`) enforce exact `HS256` (`"HS256".equalsIgnoreCase(alg)`), rejecting `alg=none`, `HS384`, and `HS512`. | `GatewaySecurityComprehensiveTest`, `JwtServiceTest`, 3x `JwtAuthorizationFilterTest`, live JWT inspection | **VERIFIED** |
| Issuer (`iss`) and audience (`aud`) validation | Medium | `JwtService` issues `iss=ecogrid-prosumer-service` and `aud=ecogrid-api`; all validators reject untrusted `iss` or `aud` claims. | `GatewaySecurityComprehensiveTest`, `JwtServiceTest`, 3x `JwtAuthorizationFilterTest` | **VERIFIED** |
| Token expiration & secret strength | High | Startup fail-fast rejects empty secrets and secrets `< 32 bytes` (`256 bits`); expired tokens return `401 TOKEN_EXPIRED`. | `JwtValidatorTest`, `JwtServiceTest`, 3x `JwtAuthorizationFilterTest` | **VERIFIED** |
| `prosumer-service` & `api-gateway` filter `ObjectMapper` lacked `JavaTimeModule` | High | Registered `JavaTimeModule` + disabled `WRITE_DATES_AS_TIMESTAMPS`; safe UUID parsing for `prosumerId` claim. | `ProsumerJwtAuthenticationFilterTest` (5 tests) | **VERIFIED** |
| `api-gateway` `isPublic()` used `path.contains("/v3/api-docs")` | High | Restricted strictly to prefix `path.startsWith("/v3/api-docs")`. | `GatewaySecurityComprehensiveTest` | **VERIFIED** |
| Gateway bypass & identity header spoofing | High | Gateway strips all client-sent `X-Auth-*` and `X-Internal-Token` headers; every downstream service independently verifies JWT signature/claims and wraps requests in `TrustedHeadersRequest` (`getHeader`, `getHeaders`, `getHeaderNames`). | `GatewaySecurityComprehensiveTest`, 3x `JwtAuthorizationFilterTest`, live direct-port `401` check | **VERIFIED** |
| Inter-service authentication (`X-Internal-Token`) | High | Constant-time `MessageDigest.isEqual` verification in filters and `SettlementController.internalStatusByTradeId`; Gateway strips external `X-Internal-Token`. | `SettlementControllerTest`, `MatchingServiceContractConsumerTest`, 3x `JwtAuthorizationFilterTest` | **VERIFIED** |
| RBAC, resource ownership & privilege escalation | High | Self-registration allows only `PROSUMER` and `BUYER`; `AccessGuard` enforces ownership and platform roles across all services. | `AccessGuardTest`, `AuthServiceTest`, `WalletControllerTest`, `ProsumerControllerTest`, `e2e_trading_flow.py` | **VERIFIED** |
| Actuator endpoint protection & DB diagnostics | High | Gateway exposes only `health,info` (`/actuator/gateway` returns `404`); `DatabaseIdentityInfoContributor` sanitized to expose only `status`, `database`, `schema`. | Live curl (`404` on `/actuator/gateway/routes`, sanitized `/actuator/info`) | **VERIFIED** |
| Config Server security | High | HTTP Basic Auth required on config endpoints, `/encrypt` & `/decrypt` denied (`403`), strong password enforced in `cloud`/`prod` profiles, zero secrets in `config-repo/`. | `ConfigServerApplicationTests` (8), `ConfigServerSecurityConfigTest` (3) | **VERIFIED** |
| Gateway security headers & CORS | Low | `SecurityHeadersFilter` attaches `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, and `Cache-Control: no-store` on `/api/**`. Explicit `CORS_ALLOWED_ORIGINS` (no wildcard `*` with credentials). | `GatewaySecurityComprehensiveTest` + live HTTP header inspection | **VERIFIED** |
| Sensitive logging hygiene | Medium | No JWTs, passwords, or secrets logged; `X-Correlation-Id` logged via MDC. | Source inspection across all 7 modules | **VERIFIED** |
| Password hashing | High | `BCryptPasswordEncoder` configured in `SecurityConfig` and used by `AuthService` & `ProsumerService` for all stored credentials. | `AuthServiceTest`, `SecurityConfig.java` | **VERIFIED** |
| SQL injection protection | High | All database queries use Spring Data JPA derived queries, parameterized `@Query` bindings, or static SQL in `DatabaseIdentityInfoContributor`; zero string-concatenated native SQL. | Static source scan across all `*/src/main/` | **VERIFIED** |
| Shared-secret HS256 trust boundary (architectural limitation) | Medium | All 5 services share symmetric `JWT_SECRET`. If a downstream service were compromised, an attacker holding `JWT_SECRET` could mint arbitrary privileged tokens (e.g., `ADMIN`). Documented limitation; asymmetric `RS256`/`ES256` (private key only in `prosumer-service`, public key/JWKS elsewhere) recommended for production. | Architectural review | **PARTIAL** (documented limitation) |
| Authentication rate limiting | Medium | No brute-force / login rate limiter (e.g., Gateway `RequestRateLimiter` + Redis or Bucket4j) is currently configured on `/api/auth/login` or `/api/auth/register`. Documented limitation for production hardening. | Source & Gateway config review | **NOT VERIFIED / LIMITATION** |
| Frontend token storage risk | Medium | JWT stored in `localStorage` (`ecogrid.auth.token`) with atomic `clearStoredSession()`, `isTokenExpired()`, and safe `JSON.parse`. Trade-off documented: `localStorage` is susceptible to XSS; mitigated by React escaping, zero `dangerouslySetInnerHTML`, and `X-Frame-Options: DENY` / `nosniff`, with `HttpOnly` cookie migration recommended for production deployments. | `ecogrid-frontend/src/tests/api-auth.test.js` + source audit | **PARTIAL** (architectural XSS trade-off documented) |
| `docker-compose.yml` secret enforcement | High | Mandatory `${JWT_SECRET:?...}` + Config Server credentials on all services; PostgreSQL bound to `127.0.0.1`. | `docker-compose.yml` static review (runtime execution `NOT VERIFIED` — Docker not installed on host) | **PARTIAL** |

> **Security Honesty Statement:** EcoGrid Phase 2 has been hardened with defense-in-depth controls and verified against common web/microservice attack classes, but **no application is claimed to be completely vulnerability-free**. The residual architectural limitations above (shared-secret HS256, absence of auth rate limiting, `localStorage` JWT trade-off, and 2 moderate non-exploitable `react-router` v6 advisories) are explicitly documented.

---

## 2. Backend Maven Dependency Vulnerability Scan (OSV.dev)

All **206 unique resolved runtime Maven artifacts** across all 7 Java service modules were extracted via `mvn dependency:list -DincludeScope=runtime` and queried against the live OSV.dev vulnerability database (`https://api.osv.dev/v1/querybatch`, Maven ecosystem):

- **Artifacts scanned:** `206` unique `groupId:artifactId:version` runtime coordinates
- **Known CVEs / OSV advisories found:** **`0`** (0 Critical, 0 High, 0 Moderate, 0 Low)
- **Key BOM versions:** Spring Boot `3.3.4`, Spring Cloud `2023.0.3`, JJWT `0.12.6`, PostgreSQL JDBC `42.7.4`, Springdoc `2.6.0`, JaCoCo `0.8.12`, Spring Cloud Contract `4.1.6`.

---

## 3. Frontend Dependency Audit (`npm audit`) & Independent Exploitability Validation

### Remediation Summary

- **Baseline:** 12 vulnerabilities (3 High, 9 Moderate).
- **After `npm audit fix`:** **0 Critical, 0 High**, 2 Moderate remaining (both tied to semver-major `react-router-dom` v6 -> v7 upgrade).

### Code-Level Exploitability Audit of Remaining 2 Moderate Advisories

An independent static code audit of every `ecogrid-frontend/src/**` file was performed for both advisories:

| Advisory | Vulnerable API / Condition | Code-Level Evidence in `ecogrid-frontend/src/` | Exploitability Assessment |
| --- | --- | --- | --- |
| `GHSA-337j-9hxr-rhxg` (Arbitrary Constructor Injection via `deserializeErrors()` in SSR hydration) | Server-Side Rendering (`StaticRouter`, `ServerRouter`, `hydrateRoot`, `createStaticHandler`, or `deserializeErrors`) | `grep` across `ecogrid-frontend/src/` confirmed **0 occurrences** of `hydrateRoot`, `StaticRouter`, `ServerRouter`, `createStaticHandler`, `createBrowserRouter`, or `deserializeErrors`. Entry point `src/main.tsx` mounts client-only `createRoot(...).render(<BrowserRouter>...)`. | **Not exploitable** in current SPA architecture. |
| `GHSA-wrjc-x8rr-h8h6` (Open redirect via backslash in `<Link>` / `useNavigate`) | Passing untrusted/attacker-controlled URLs or query-string redirect targets into `<Link to={...}>` or `navigate(...)` | `grep` across all 78 frontend source files verified **100% of `<Link>`, `<NavLink>`, `<Navigate>`, and `navigate()` calls** use either hardcoded static paths (`"/login"`, `"/register"`, `"/"`, `"/403"`, `NAV_BY_ROLE`), the closed 4-role switch `roleHomePath(role)`, or `/buyer/transactions?tradeId=${trade.tradeId}` / `/prosumer/settlements?tradeId=${trade.tradeId}` (where path prefix is hardcoded and `tradeId` is a query param from authenticated API data). Zero `next`/`redirect`/`returnUrl` query params are read or passed to router navigation. | **Not exploitable** in current codebase; schedule controlled React Router v7 upgrade post-submission. |

---

## 4. Secret & Credential Hygiene

- Zero `.env` files, private keys, database passwords, or live JWT tokens committed to Git.
- Every staged diff is verified free of secrets before commit.
