# Known Limitations & Honest Engineering Boundaries

1. **Review 1 Official Task List Not Present in Repository (Criterion 5 Blocker):**
   - No faculty-issued Review 1 task list was found anywhere in the repository. Criterion 5 (`docs/phase-2/REVIEW_1_TASK_TRACEABILITY.md`) is explicitly marked **BLOCKED** pending the official task sheet rather than inventing tasks.
2. **Docker Runtime Not Executed Locally:**
   - The `docker` CLI / Docker Desktop is not installed on the macOS development host, so `docker compose config` and `docker compose up` could not be executed locally. All Dockerfiles and `docker-compose.yml` were updated carefully (including `config-server`, `coverage-report/pom.xml`, mandatory `JWT_SECRET` on all services, healthchecks, and localhost DB binding) and should be runtime-verified on a Docker-enabled host.
3. **GitHub Actions Remote Execution Awaits Push:**
   - `.github/workflows/ci.yml` has been updated for `phase-2`, contract tests, JaCoCo uploads, and `npm audit --audit-level=high`, but remote GitHub Actions execution will trigger only after authorized `git push origin phase-2`.
4. **Simulated Energy Delivery, Wallet Payments & Micro-Ledger:**
   - Wallet balances (`currency: "INR"`, `simulated: true`), energy transfers, and the SHA-256 micro-ledger are software simulations persisted in PostgreSQL — not real electricity grid telemetry/dispatch, real-money payment processing, or a decentralized blockchain.
5. **Eventual Cross-Service Consistency (Transactional Outbox):**
   - Settlement uses a single-database atomic transaction + transactional outbox with at-least-once idempotent delivery and a verified stale-lease guard. It does not claim distributed 2PC or global exactly-once execution.
6. **Remaining Moderate npm Advisories (`react-router-dom` v6.x):**
   - Two moderate advisories remain in `react-router` / `react-router-dom` (`GHSA-337j-9hxr-rhxg` SSR hydration and `GHSA-wrjc-x8rr-h8h6` backslash open redirect) because remediation requires a semver-major upgrade to v7. Neither is exploitable in EcoGrid's pure client-side Vite SPA with static routes.
7. **Token Revocation / Stateless JWT Trade-off:**
   - JWTs are stateless with configurable expiry (`JWT_EXPIRATION_MS`); logout clears browser storage immediately, while previously issued tokens remain valid until expiry unless a token denylist/short-lived refresh-token flow is added in a future phase.
