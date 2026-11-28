# Known Limitations & Honest Engineering Boundaries

1. **Docker Runtime Not Executed Locally:**
   - The `docker` CLI / Docker Desktop is not installed on the macOS development host, so `docker compose config` and `docker compose up` could not be executed locally. All Dockerfiles and `docker-compose.yml` were updated carefully (including `config-server`, `coverage-report/pom.xml`, mandatory `JWT_SECRET` on all services, healthchecks, and localhost DB binding) and should be runtime-verified on a Docker-enabled host using the commands in `docs/phase-2/FINAL_ACCEPTANCE_REPORT.md`.
2. **GitHub Actions Remote Execution Awaits Push:**
   - `.github/workflows/ci.yml` has been updated for `phase-2` with `backend` (Maven + Spring Cloud Contract + JaCoCo), `frontend` (lint + unit tests + build + `npm audit --audit-level=high`), and `e2e` (live microservices + `e2e_trading_flow.py` + Playwright Chromium) jobs, but remote GitHub Actions execution will trigger only after authorized `git push origin phase-2`.
3. **Simulated Energy Delivery, Wallet Payments & Micro-Ledger:**
   - Wallet balances (`currency: "INR"`, `simulated: true`), energy transfers, and the SHA-256 micro-ledger are software simulations persisted in PostgreSQL — not real electricity grid telemetry/dispatch, real-money payment processing, or a decentralized blockchain.
4. **Eventual Cross-Service Consistency (Transactional Outbox):**
   - Settlement uses a single-database atomic transaction + transactional outbox with at-least-once idempotent delivery and a verified stale-lease guard. It does not claim distributed 2PC or global exactly-once execution.
5. **Remaining Moderate npm Advisories (`react-router-dom` v6.x):**
   - Two moderate advisories remain in `react-router` / `react-router-dom` (`GHSA-337j-9hxr-rhxg` SSR hydration and `GHSA-wrjc-x8rr-h8h6` backslash open redirect) because remediation requires a semver-major upgrade to v7. Independent code-level inspection verified neither is exploitable in EcoGrid's pure client-side Vite SPA with static routes.
6. **Token Storage, Shared-Secret HS256 & Stateless JWT Trade-offs:**
   - JWTs are stored in `localStorage` (mitigated via React escaping, zero `dangerouslySetInnerHTML`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, and atomic `clearStoredSession()`) and are stateless until expiry (`JWT_EXPIRATION_MS`).
   - Because all 5 services share the symmetric `JWT_SECRET` for `HS256`, a compromised downstream service holding `JWT_SECRET` could theoretically mint privileged tokens. Migrating to asymmetric `RS256`/`ES256` (private key only in `prosumer-service`, public key/JWKS elsewhere), `HttpOnly` cookies, and short-lived refresh tokens is recommended for production hardening.
7. **Authentication Rate Limiting Not Configured:**
   - `/api/auth/login` and `/api/auth/register` do not currently enforce IP/account rate limiting (e.g., Spring Cloud Gateway `RequestRateLimiter` with Redis or Bucket4j). Adding rate limiting is recommended before internet-facing deployment.
