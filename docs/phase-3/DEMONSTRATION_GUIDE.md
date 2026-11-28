# EcoGrid P2P — Phase 3 Final Review Demonstration Guide (10–15 Minutes)

## Pre-Demo Preparation

1. **Primary (Cloud, once provisioned):** Open the public deployment URL from `terraform output application_http_url` (or configured HTTPS domain).
2. **Fallback (Local Docker — Offline Safe):** Run `bash scripts/docker_up.sh` and verify `http://localhost:4173` and `http://localhost:8080/swagger-ui.html`.
3. **Seeded Demo Accounts (local/demo DB only):**
   - `admin@example.com` / `Password@123` (`ADMIN`)
   - `operator@example.com` / `Password@123` (`OPERATOR`)
   - `prosumer@example.com` / `Password@123` (`PROSUMER`)
   - `buyer@example.com` / `Password@123` (`BUYER`)

---

## 7-Part Live Demonstration Sequence

| Part | Duration | Walkthrough & Talking Points |
| --- | --- | --- |
| **1. Introduction** | 1.5 min | P2P renewable energy trading problem statement; why SOA microservices (independent scaling, fault isolation, domain boundaries). |
| **2. Architecture** | 2 min | Show `docs/phase-3/ARCHITECTURE.md` diagrams: API Gateway, Config Server, Eureka, 4 domain services, PostgreSQL logical DB isolation, HS256 JWT + Rate Limiting. |
| **3. Existing Workflows** | 2.5 min | Log in as `PROSUMER` -> submit telemetry (`/prosumer/telemetry`) -> publish energy listing (`/prosumer/sell`). Log in as `BUYER` -> deposit simulated INR (`/buyer/wallet`) -> view Marketplace. |
| **4. New Phase 3 Innovation** | 3 min | Open **Smart Energy Optimizer** (`/buyer/optimizer`): enter `20 kWh`, switch between `LOWEST_COST`, `BEST_AVAILABILITY`, and `BALANCED`, highlight multi-seller breakdown, weighted avg INR/kWh, deterministic explanations & warnings, click **Execute recommended plan**, advance trade to `TRANSFER`, settle as seller, verify wallet & SHA-256 settlement ledger. |
| **5. Testing & Quality** | 2 min | Show `mvn -B clean verify` (**287/287 PASS**, **90.2% LINE** JaCoCo), `npm test` (**22/22 PASS**), Playwright E2E specs, and `.github/workflows/ci.yml` (4 jobs including Terraform validation). |
| **6. Docker & Terraform IaC** | 2 min | Walk through `compose.prod.yaml` (zero exposed DB/internal ports), `docker/nginx/prod.conf`, and `infrastructure/terraform/` (`apis.tf`, `network.tf`, `firewall.tf`, `compute.tf`, GCP IAP keyless SSH, `e2-standard-2` cost estimate). |
| **7. Conclusion** | 1 min | Summarize Phase 3 deliverables, security hardening, honest limitations (simulated wallets, single-host deployment), and future scope (Redis distributed rate limiting, smart-meter hardware integration). |
