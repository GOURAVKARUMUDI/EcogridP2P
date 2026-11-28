# JWT Authentication & Security Architecture

## 1. Defense-in-Depth Security Model

EcoGrid enforces authentication and authorization at **two independent layers**:

1. **API Gateway (`JwtAuthenticationFilter` + `JwtValidator`):** Validates every non-public request, strips all client-supplied `X-Auth-*` and `X-Internal-Token` headers (even on public routes), verifies JWT signature/expiry/algorithm/issuer, and forwards verified identity headers.
2. **Every Business Microservice (`prosumer-service/JwtAuthenticationFilter` and `telemetry/matching/settlement` `JwtAuthorizationFilter`):** Independently validates `Authorization: Bearer <jwt>` and **completely ignores** client-supplied `X-Auth-*` headers via `TrustedHeadersRequest`. Direct calls bypassing the Gateway without a valid JWT or `X-Internal-Token` are rejected with HTTP `401`.

## 2. JWT Authentication & RBAC Sequence Diagram

```mermaid
sequenceDiagram
    actor User as Client (SPA / Postman)
    participant GW as API Gateway (:8080)
    participant PS as Prosumer Service (:8081)
    participant MS as Matching Service (:8083)

    User->>GW: POST /api/auth/login {email, password}
    GW->>GW: Strip client X-Auth-* & X-Internal-Token
    GW->>PS: Forward login request
    PS->>PS: Verify BCrypt hash & ACTIVE account status
    PS->>PS: Sign HS256 JWT (iss=ecogrid-prosumer-service, sub, role, prosumerId, exp)
    PS-->>GW: 200 OK {token, expiresAt, prosumer}
    GW-->>User: 200 OK + Security Headers + X-Correlation-Id

    User->>GW: POST /api/matching/list (Bearer JWT + spoofed X-Auth-Role: ADMIN)
    GW->>GW: Validate JWT signature, HMAC alg, issuer, exp
    GW->>GW: Strip spoofed X-Auth-*, attach verified claims
    GW->>MS: Forward request + Bearer JWT
    MS->>MS: JwtAuthorizationFilter re-verifies JWT & wraps TrustedHeadersRequest
    MS->>MS: AccessGuard checks role=PROSUMER && callerId==sellerId
    alt Authorized owner
        MS-->>GW: 201 Created (ListingResponse)
        GW-->>User: 201 Created
    else Wrong role or non-owner
        MS-->>GW: 403 ACCESS_DENIED
        GW-->>User: 403 ACCESS_DENIED
    end
```

## 3. Hardened Security Controls (Phase 2)

| Control | Implementation | Verification |
| --- | --- | --- |
| Password Hashing | `BCryptPasswordEncoder` in `prosumer-service` | `AuthServiceTest`, PostgreSQL persistence |
| JWT Signing & Algorithm Guard | `JwtService` signs explicitly with `Jwts.SIG.HS256` and `iss=ecogrid-prosumer-service`; validators allow only HMAC family (`HS256`/`HS384`/`HS512`), rejecting `alg=none` and asymmetric confusion | `JwtServiceTest`, `JwtValidatorTest`, `ProsumerJwtAuthenticationFilterTest`, `GatewaySecurityComprehensiveTest` |
| Minimum Secret Strength | Fails fast on startup if `JWT_SECRET` is blank or `< 32 bytes` (256 bits) | `JwtValidatorTest`, `GatewaySecurityComprehensiveTest` |
| Privilege Escalation Prevention | Public `/api/auth/register` strictly restricts `accountType` to `{PROSUMER, BUYER}`; `ADMIN`/`OPERATOR` rejected with `400 INVALID_ROLE` | `AuthControllerTest`, `AuthServiceTest`, `e2e_trading_flow.py` |
| Header Spoofing Protection | Gateway strips all `X-Auth-*` and `X-Internal-Token`; downstream services wrap `HttpServletRequest` via `TrustedHeadersRequest` discarding all client identity headers | `GatewaySecurityComprehensiveTest`, `JwtAuthorizationFilterTest` (all 3 services), `e2e_trading_flow.py` |
| Path-Traversal Fix on Docs Allowlist | Removed broad `path.contains("/v3/api-docs")` in Gateway `isPublic`; restricted strictly to `/v3/api-docs` prefix | `GatewaySecurityComprehensiveTest.testApiPathContainingApiDocs_requiresAuth` |
| Structured 401 JSON Serialization | Registered `JavaTimeModule` in `prosumer-service` & `api-gateway` auth filters; guarded non-UUID `prosumerId` claims (returns 401, never 500); distinguished `TOKEN_EXPIRED` vs `TOKEN_INVALID` | `ProsumerJwtAuthenticationFilterTest` (5 tests) |
| Inter-Service Authentication | Constant-time `MessageDigest.isEqual` check on `X-Internal-Token` for Settlement ↔ Matching internal calls; external callers attempting `PATCH -> SETTLED` or `GET /api/settlement/internal/...` receive `403` | Spring Cloud Contract tests + `e2e_trading_flow.py` |
| Defensive HTTP Headers | `SecurityHeadersFilter` attaches `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, `Cache-Control: no-store` on `/api/**` | `GatewaySecurityComprehensiveTest` + live curl evidence |
| Actuator Lockdown | Removed `/actuator/gateway` from Gateway web exposure (`404`); sanitized `/actuator/info` DB diagnostics | Live evidence (`config-and-discovery-verification.txt`) |
| CORS Policy | Strict origin allow-list (`CORS_ALLOWED_ORIGINS`), explicit methods/headers, no wildcard credentials | `CorsConfig.java` |
