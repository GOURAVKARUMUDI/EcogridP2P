# EcoGrid P2P — Final Review Demonstration Guide

**Live Azure URL (primary):** https://ecogrid-p2p-gourav.southindia.cloudapp.azure.com  
**Demo accounts (synthetic seed data):** `buyer@example.com`, `prosumer@example.com`, `admin@example.com` — password `Password@123`  
**Local fallback:** `https://localhost:8443` via `compose.prod.yaml` (self-signed placeholder certificate; see LOCAL_DEPLOYMENT.md)
**Alternative Dev Compose URLs:** `http://localhost:4173` (frontend) & `http://localhost:8080` (API Gateway) via `docker-compose.yml`

## Pre-Demo Startup (Zero Internet Dependency Once Images Are Built)
```bash
cp .env.example .env && chmod 600 .env
# Set strong DB_PASSWORD, CONFIG_SERVER_PASSWORD, JWT_SECRET, INTERNAL_SERVICE_TOKEN
# Set HTTP_PORT=8088, VITE_API_BASE_URL=, CORS_ALLOWED_ORIGINS=http://localhost:8088
docker compose -f compose.prod.yaml up -d --build --wait
docker compose -f compose.prod.yaml ps
```

**Seeded Demo Accounts (Password: `Password@123`):**
- `admin@example.com` (`ADMIN`)
- `operator@example.com` (`OPERATOR`)
- `prosumer@example.com` (`PROSUMER`)
- `buyer@example.com` (`BUYER`)

---

## 13-Step End-to-End Live Demonstration Script (10–15 Minutes)

1. **Application Startup & Container Health:** Run `docker compose -f compose.prod.yaml ps` showing all 10 containers `healthy` and only `ecogrid-reverse-proxy` exposing port `8088`.
2. **User Login & RBAC:** Sign in at `http://localhost:8088/login` as `prosumer@example.com`; show role-based navigation and JWT protection.
3. **Telemetry Workflow:** Open `/prosumer/telemetry` and submit a new smart-meter reading (e.g., `25 kWh` generated, `5 kWh` consumed -> `20 kWh` net surplus).
4. **Prosumer Energy Listing:** Open `/prosumer/sell` and publish a surplus listing (e.g., `15 kWh` at `₹4.50/kWh`).
5. **Buyer Energy Discovery:** Sign in as `buyer@example.com`, open `/buyer/marketplace`, search/sort active listings, and click **Try Smart Energy Optimizer**.
6. **Smart Energy Optimizer Recommendation:** On `/buyer/optimizer`, request `20 kWh`, switch between `LOWEST_COST`, `BEST_AVAILABILITY`, and `BALANCED`, showing multi-seller allocations, weighted average INR/kWh, deterministic explanations, and non-binding quote warnings.
7. **Multi-Seller Purchase Execution:** Click **Execute recommended plan** to atomically lock listings and create `MATCHED` trades.
8. **Energy Matching & Trade Lifecycle:** Open `/buyer/trades`, advance a matched trade to `TRANSFER`.
9. **Simulated Wallet & Settlement:** Deposit simulated INR on `/buyer/wallet`, sign in as seller, settle on `/prosumer/settlements`, and show SHA-256 settlement hash verification.
10. **Transaction History:** Open `/buyer/transactions` and `/buyer/wallet` showing exact debit/credit conservation.
11. **Database Persistence & Restart Recovery:** Restart `ecogrid-postgres` and `ecogrid-matching-service`, reload the browser, and confirm all users, listings, trades, and wallets persist intact.
12. **Automated Testing Results:** Present `mvn -B verify` (293/293 PASS, 90.6% LINE / 81.1% BRANCH), `npm test` (22/22 PASS, 0 vulnerabilities), Playwright E2E (7/7 PASS), and GitHub Actions CI run.
13. **Cloud Infrastructure:** Show `infrastructure/terraform/*.tf`, `terraform state list` (10 resources), the `ecogrid-p2p-rg` resource group in the Azure portal, `docker compose -f compose.prod.yaml ps` on the VM over SSH (10 healthy), and the padlock / certificate on the live URL. Mention cost (~$3.17/day on Free Trial credit, spending limit On).
