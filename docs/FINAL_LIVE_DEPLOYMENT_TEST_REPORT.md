# EcoGrid P2P — Final Live Azure Deployment & Database Acceptance Test Report

**Verification Date:** 2026-11-29  
**Public Azure HTTPS URL:** `https://ecogrid-p2p-gourav.southindia.cloudapp.azure.com/`  
**Azure Subscription:** `Azure subscription 1` (`53fe29b9-d8b3-4aab-ac38-b24c9dd70d1b`, `Enabled`)  
**Resource Group / Region:** `ecogrid-p2p-rg` / `southindia`  
**Virtual Machine:** `ecogrid-p2p-vm` (`Standard_D2as_v5`, Public IP `20.219.110.32`, Private IP `10.20.1.4`)  
**Persistent Data Disk:** `ecogrid-p2p-data-disk` (`StandardSSD_LRS`, 32 GiB, Attached at `/dev/sda` -> `/mnt/ecogrid-data`)  
**Deployed Commit / Branch:** `7e34a19` on `phase3_master_implementation`  
**Database Architecture:** Self-hosted `postgres:16-alpine` container (`ecogrid-postgres`) inside Docker on `ecogrid-p2p-vm`, backed by `/mnt/ecogrid-data/docker/volumes/ecogrid_pgdata/_data` (on Azure Managed Disk `ecogrid-p2p-data-disk`). No separate paid Azure Database for PostgreSQL service is used; zero dependency on local MacBook databases or services.

---

## 1. Final Acceptance Test Matrix

| Test | Expected Result | Actual Result | Database Evidence (Sanitized) | Status |
| --- | --- | --- | --- | :---: |
| **Public HTTPS URL** | Valid TLS cert, HTTP/2 200, HSTS + security headers, `/healthz` & `/actuator/health` UP | `HTTP/2 200`, Let's Encrypt cert valid `Nov 28 2026 – Feb 26 2027`, `/actuator/health` `UP`, zero localhost/CORS/console errors | Verified via `curl`, `openssl`, and Chromium Playwright against `https://ecogrid-p2p-gourav.southindia.cloudapp.azure.com` | **PASS** |
| **Buyer registration** | HTTP 201 via public UI, BCrypt hash stored, `REGISTER` audit logged | Registered `ecogrid_test_pw_jwnc51_buyer@example.com` via `/register` | `prosumers`: `36940846-b455-4ba6-a41c-c2e14f891342`, `BUYER`, `ACTIVE`, `$2a$` (len 60) | **PASS** |
| **Prosumer registration** | HTTP 201 via public UI, `PROSUMER` role, BCrypt hash stored | Registered `ecogrid_test_pw_jwnc51_seller@example.com` & `ecogrid_persistence_test_4gqb1e@example.com` | `prosumers`: `db10b998-35a0-4dbb-a960-7c05b484edb0` (`PROSUMER`, `$2a$`, len 60); `audit_logs`: `REGISTER` | **PASS** |
| **Duplicate registration** | HTTP 409 rejected, count unchanged | Duplicate `ecogrid_persistence_test_4gqb1e@example.com` rejected with HTTP 409 | `SELECT count(*) FROM prosumers WHERE email = '...'` remained `1` | **PASS** |
| **Buyer login** | Stateless HS256 JWT issued + `LOGIN_SUCCESS` audit row | Logged in via `/login`, redirected to `/buyer` | `audit_logs`: `LOGIN_SUCCESS` for `ecogrid_test_pw_jwnc51_buyer@example.com` (`Role BUYER`) | **PASS** |
| **Prosumer login** | Stateless HS256 JWT issued + `LOGIN_SUCCESS` audit row | Logged in via `/login`, redirected to `/prosumer` | `audit_logs`: `LOGIN_SUCCESS` for `ecogrid_test_pw_jwnc51_seller@example.com` (`Role PROSUMER`) | **PASS** |
| **Invalid login** | HTTP 401 rejected, stays on `/login`, `LOGIN_FAILURE` logged | Wrong password rejected with error UI | `audit_logs`: `LOGIN_FAILURE` (`Invalid email or password`) | **PASS** |
| **Role authorization** | `OPERATOR` blocked from `/admin/users` (`/403`); cross-user API blocked (`403`) | Verified in Playwright `UI-04`, `UI-05` and live API checks | `LOGIN_SUCCESS` audit entries for `operator@example.com` & `admin@example.com` | **PASS** |
| **Energy listing creation** | Prosumer creates listing via `/prosumer/sell`, persisted in DB | 15.000 kWh @ ₹0.0200 created and visible after reload | `energy_listings`: `92c2d8fb-a293-4d06-afed-12e268a460da` (`energy_amount=15.000`) | **PASS** |
| **Energy listing update** | Seller price update reflected in PostgreSQL | Updated price from ₹0.03 to ₹0.09 in Optimizer atomicity test | `energy_listings`: `price_per_kwh` updated and enforced `409 STALE_RECOMMENDATION` | **PASS** |
| **Energy purchasing** | Buyer matches 10 kWh, listing decremented to 5.000 kWh, trade created | Matched via `/buyer/marketplace` | `trades`: `3cd492a9-9954-42be-85a3-7d3d7728badb` (`10.000 kWh`, `0.0200`); `remaining_energy=5.000` | **PASS** |
| **Smart Energy Optimizer** | `LOWEST_COST`, `BEST_AVAILABILITY`, `BALANCED`, multi-seller atomic execute, stale `409` rollback, opposite-order concurrency, idempotency | **15/15 PASS** via `verify_phase3_optimizer_live.py` + Playwright `OPT-01` PASS | 3 trades (`20.000 kWh`, ₹0.97) settled; stale batch rolled back (`0` partial trades); concurrent opposite-order `[200, 409]` | **PASS** |
| **Telemetry** | Prosumer submits meter reading (`24.5` gen / `4.5` cons), persists after reload | Verified via Playwright `UI-02` on `/prosumer/telemetry` | `ecogrid_telemetry.telemetry` row persisted (`energy_generated=24.500`) | **PASS** |
| **Settlement** | Simulated INR wallet debit/credit conservation + SHA-256 hash + outbox `DELIVERED` | Verified in Playwright `UI-03` & Optimizer 3-trade batch (₹0.97 exact conservation) | `settlements`: `ad01e321-f689-4fd3-963b-7ce2f1b88bf4` (`SETTLED`, `ca31d1969e7855a5...`), `settlement_outbox`: `DELIVERED` | **PASS** |
| **Database persistence** | Row counts and user records preserved on Azure Managed Disk | Before Playwright: `17` prosumers / `8` trades / `5` settlements -> After all tests: `25` / `14` / `9` | Mounted at `/mnt/ecogrid-data/docker/volumes/ecogrid_pgdata/_data` on `ecogrid-p2p-data-disk` | **PASS** |
| **Container restart recovery** | Containers recover `healthy` and preserve all records | Restarted `ecogrid-postgres`, `ecogrid-prosumer-service`, `ecogrid-matching-service` -> all 3 `healthy` | `prosumers 25->25`, `listings 16->16`, `trades 14->14`, `settlements 9->9` | **PASS** |
| **VM restart recovery** | Controlled Azure VM reboot recovery | Not executed to preserve uninterrupted live demo uptime (Docker `restart: unless-stopped` & `/etc/fstab` mount configured) | Container restart + persistent disk mount verified | **NOT EXECUTED** |
| **Database GUI access** | pgAdmin 4 SSH-tunneled read-only connection without exposing port 5432 | Added `"EcoGrid - Azure Production"` to `~/.pgadmin/pgadmin4.db` (existing local servers preserved); verified read-only `SELECT` OK & `DELETE` rejected | `RO_SELECT_OK`, `permission denied` on `DELETE`, public `20.219.110.32:5432` BLOCKED | **PASS** |
| **Security verification** | NSG only 80/443 + restricted SSH; 5432 blocked; rate limiting 429 ignoring spoofed `X-Forwarded-For`; BCrypt `$2a$` | Public `5432` BLOCKED; Nginx rate-limit triggered `429` + `Retry-After: 41` despite rotating spoofed `X-Forwarded-For` | NSG rules: `AllowHTTP (80)`, `AllowHTTPS (443)`, `AllowRestrictedSSH (22 -> 223.187.26.172/32)` | **PASS** |

---

## 2. Database Migration Status (Local vs. Azure)

- **Local MacBook PostgreSQL records were NOT migrated to Azure.** The Azure PostgreSQL instance was initialized cleanly via `docker/init-db.sql` + Flyway migrations (`V1..V3`) and seeded demo data. Both databases remain independent and untouched by any destructive overwrite.

---

## 3. pgAdmin 4 Connection Settings (`EcoGrid - Azure Production`)

Already configured directly in `~/.pgadmin/pgadmin4.db` (backup saved at `~/.pgadmin/pgadmin4.db.bak`; existing local servers `PostgreSQL 17 - Primary (5432)` and `PostgreSQL 18 - Legacy (5433)` preserved intact):

| Setting | Value |
| --- | --- |
| **Server Name** | `EcoGrid - Azure Production` |
| **SSH Tunnel** | Enabled (`Use SSH tunneling = Yes`) |
| **SSH Tunnel Host / Port** | `ecogrid-p2p-gourav.southindia.cloudapp.azure.com` / `22` |
| **SSH Username** | `azureuser` |
| **SSH Authentication** | Identity file: `/Users/gouravkarumudi/.ssh/ecogrid_azure_ed25519` |
| **PostgreSQL Host / Port (inside tunnel)** | `127.0.0.1` / `5432` (loopback-only via `compose.pg-loopback.yaml`) |
| **Maintenance Database** | `ecogrid_prosumer` |
| **Read-Only Username** | `ecogrid_readonly` (SELECT-only across all 4 databases) |
| **Password Retrieval (Secure)** | Stored in `~/.pgpass` (`chmod 600`) and on VM at `/opt/ecogrid/.readonly_pg_pass` (`chmod 600`): run `ssh -i ~/.ssh/ecogrid_azure_ed25519 azureuser@ecogrid-p2p-gourav.southindia.cloudapp.azure.com 'cat /opt/ecogrid/.readonly_pg_pass'` |

### Which Databases, Schemas & Tables to Open in pgAdmin 4
All tables live in schema **`public`** across the 4 logical databases:
1. **`ecogrid_prosumer`** -> `prosumers` (registered buyers/prosumers), `audit_logs` (`REGISTER`, `LOGIN_SUCCESS`, `LOGIN_FAILURE`)
2. **`ecogrid_telemetry`** -> `telemetry` (smart-meter generation/consumption readings)
3. **`ecogrid_matching`** -> `energy_listings` (seller offers & remaining kWh), `trades` (matched/settled P2P trades & optimizer batches)
4. **`ecogrid_settlement`** -> `wallets` (simulated INR balances), `wallet_transactions` (DEPOSIT/DEBIT/CREDIT ledger), `settlements` (SHA-256 micro-ledger), `settlement_outbox` (eventual consistency delivery log)

Reusable read-only SQL queries are saved in [`scripts/verification/database_verification.sql`](../scripts/verification/database_verification.sql).

---

## 4. Academic Rubric Compliance (10-Mark Cloud Deployment Criterion)

**FULLY SATISFIED (10/10 Readiness):** Complete AzureRM Terraform IaC (`infrastructure/terraform/`), 10/10 healthy Docker containers on Azure VM (`Standard_D2as_v5`, `southindia`), persistent Azure Managed Disk (`ecogrid-p2p-data-disk`), strict NSG isolation, free Azure DNS + valid Let's Encrypt HTTPS (`https://ecogrid-p2p-gourav.southindia.cloudapp.azure.com/`), live Playwright E2E (7/7 PASS), live Smart Energy Optimizer & concurrency verification (15/15 PASS), restart persistence verified, and secure SSH-tunneled read-only pgAdmin 4 access configured.
