# Phase 2 Security & Dependency Audit

**Audit Date:** 2026-11-28  
**Branch:** `phase-2`

---

## 1. Application Security Remediation Summary

| Finding | Severity | Remediation Applied | Verification |
| --- | --- | --- | --- |
| `prosumer-service` & `api-gateway` auth filter `ObjectMapper` lacked `JavaTimeModule` (direct invalid JWT threw HTTP 500 on `Instant` serialization) | High | Registered `JavaTimeModule` + disabled `WRITE_DATES_AS_TIMESTAMPS`; added `TOKEN_EXPIRED` differentiation and safe UUID parsing | `ProsumerJwtAuthenticationFilterTest` (5 tests) |
| `api-gateway` `isPublic()` used `path.contains("/v3/api-docs")` | High | Restricted strictly to prefix `path.startsWith("/v3/api-docs")` | `GatewaySecurityComprehensiveTest` |
| Unauthenticated `/actuator/gateway` exposed on API Gateway | High | Restricted `management.endpoints.web.exposure.include=health,info` | Live HTTP `404` verified |
| `docker-compose.yml` omitted `JWT_SECRET` on telemetry, matching, and settlement services | High | Added mandatory `${JWT_SECRET:?...}` + Config Server credentials across all 5 services; bound PostgreSQL port to `127.0.0.1` | `docker-compose.yml` review |
| `DatabaseIdentityInfoContributor` exposed `db_user`, `serverAddr`, `serverPort`, `backendPid` on public `/actuator/info` | Medium | Sanitized to expose only `status`, `database`, `schema` | Live `/actuator/info` verified |
| Missing explicit JWT algorithm verification & issuer check | Medium | `JwtService` signs `HS256` with `iss=ecogrid-prosumer-service`; all validators allow only HMAC family (`HS256`/`HS384`/`HS512`) and reject `alg=none` and untrusted issuers | `GatewaySecurityComprehensiveTest`, `ProsumerJwtAuthenticationFilterTest` |
| Missing Gateway HTTP security response headers | Low | Added `SecurityHeadersFilter` (`X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Cache-Control: no-store` on `/api/**`) | Unit test + live curl headers |
| Public Config Server risk | High | Protected `config-server` with HTTP Basic Auth, denied `/encrypt`/`/decrypt`, enforced strong password in `cloud`/`prod` profiles, zero secrets in `config-repo/` | `ConfigServerApplicationTests` + `ConfigServerSecurityConfigTest` |
| Frontend 401 left stale `ecogrid.auth.prosumer` in `localStorage` | Low | Added atomic `clearStoredSession()`, `isTokenExpired()`, and safe `JSON.parse` guard | Frontend unit tests (17/17) |

---

## 2. Frontend Dependency Audit (`npm audit`)

### Before Remediation (Baseline)

- **12 vulnerabilities:** 3 High (`vite`, `follow-redirects`, `source-map-js`), 9 Moderate (`@typescript-eslint/*`, `minimatch`, `postcss-selector-parser`, `react-router`, `react-router-dom`).

### After Non-Breaking Remediation (`npm audit fix`)

- **Resolved 10 of 12 vulnerabilities** — **0 Critical, 0 High**!
- **Remaining 2 Moderate vulnerabilities** (both require semver-major `react-router-dom@7.18.7`):

| Package | Advisory | Severity | Direct/Transitive | Prod/Dev | Exploitability in EcoGrid | Mitigation & Future Action |
| --- | --- | --- | --- | --- | --- | --- |
| `react-router` / `react-router-dom` (`^6.28.1`) | `GHSA-337j-9hxr-rhxg`: Arbitrary Constructor Injection via `deserializeErrors()` in SSR Hydration | Moderate | Direct (`react-router-dom`) / Transitive (`react-router`) | Prod | **Not exploitable:** EcoGrid is a pure client-side Vite SPA with zero Server-Side Rendering (SSR) or hydration. | CI enforces `npm audit --audit-level=high`; schedule controlled v7 migration post-submission. |
| `react-router` / `react-router-dom` (`^6.28.1`) | `GHSA-wrjc-x8rr-h8h6`: Open redirect via backslash in `<Link>` / `useNavigate` | Moderate | Direct / Transitive | Prod | **Not exploitable:** All `<Link>` and `navigate()` targets in EcoGrid are static internal routes (no user-supplied redirect URL parameters). | Maintain static-route-only navigation; upgrade to `react-router-dom` v7 in a dedicated major-version PR. |

### Deprecated Dependencies Evaluation

- **ESLint 9.17.0 / `@typescript-eslint/*` 8.x:** Updated via `npm audit fix`; zero lint errors/warnings with flat config (`eslint.config.js`).
- **Recharts 2.13.3:** Retained on 2.x to avoid breaking chart component APIs in React 18; zero high/critical CVEs reported by `npm audit`.

---

## 3. Backend Dependency & Secret Hygiene

- Spring Boot `3.3.4`, Spring Cloud `2023.0.3`, JJWT `0.12.6`, Springdoc `2.6.0`, JaCoCo `0.8.12`, Spring Cloud Contract `4.1.6` — all aligned with official BOMs without unsupported version skew.
- Zero secrets, `.env` files, private keys, or live JWTs committed to Git.
