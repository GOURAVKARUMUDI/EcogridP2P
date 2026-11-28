# EcoGrid — Peer-to-Peer Renewable Energy Trading (PS050)

EcoGrid lets households and organisations that produce renewable energy ("prosumers") list surplus kWh for sale, and lets buyers purchase it directly from them. It is a Spring Boot microservices backend with a React frontend.

> **What is simulated.** Trades, wallet balances and "energy transfer" are software records only. No real money moves (the wallet is demo INR with a "simulated" flag), and no physical electricity is dispatched. The SHA-256 "micro-ledger" is an integrity check inside one database, not a blockchain. See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Services

| Service | Port | Owns | Purpose |
|---|---|---|---|
| `eureka-server` | 8761 | — | Service registry |
| `api-gateway` | 8080 | — | Single entry point: routing via Eureka, JWT check, CORS, correlation IDs, Swagger aggregation |
| `prosumer-service` | 8081 | `prosumers`, `audit_logs` | Registration, login (BCrypt + JWT), profiles, admin user management, audit trail |
| `telemetry-service` | 8082 | `telemetry` | Meter readings: kWh generated / consumed |
| `matching-service` | 8083 | `energy_listings`, `trades` | Listings, price-time matching engine, trade lifecycle |
| `settlement-service` | 8084 | `settlements`, `wallets`, `wallet_transactions` | Settlement, simulated wallet, SHA-256 micro-ledger |
| `ecogrid-frontend` | 5173 (dev) | — | React + TypeScript UI for 4 roles |

Roles: `PROSUMER` (sells and buys), `BUYER` (buys), `OPERATOR` (grid monitoring), `ADMIN` (platform administration). Only `PROSUMER` and `BUYER` can self-register.

## Quick start (macOS / Linux, local PostgreSQL)

Prerequisites: Java 17+, Maven 3.9+, Node 20+, PostgreSQL 15+ on port 5432 (or 5433).

```bash
createdb ecogrid_p2p
```

```bash
for f in supabase/migrations/*.sql; do psql -d ecogrid_p2p -v ON_ERROR_STOP=1 -f "$f"; done
```

```bash
psql -d ecogrid_p2p -f supabase/seed.sql
```

The services read `DB_USERNAME` / `DB_PASSWORD` (defaults `postgres` / `root`) and `JWT_SECRET` (a dev-only default is built in; always set your own outside local development). Then:

```bash
mvn clean package -DskipTests && bash scripts/start_services.sh
```

```bash
npm --prefix ecogrid-frontend install && npm --prefix ecogrid-frontend run dev
```

Open http://localhost:5173. Demo accounts (password `Password@123`, from `supabase/seed.sql`): `admin@example.com`, `operator@example.com`, `prosumer@example.com`, `buyer@example.com`. The login page has one-click buttons for each.

Useful URLs: Eureka dashboard http://localhost:8761 · Swagger UI (all services) http://localhost:8080/swagger-ui.html · Gateway health http://localhost:8080/actuator/health

Stop everything with `bash scripts/stop_services.sh`. On macOS you can also double-click `start-all.command` / `stop-all.command`.

## Docker Compose

```bash
cp .env.example .env
```

Fill in `JWT_SECRET`, `INTERNAL_SERVICE_TOKEN` and `DB_PASSWORD`, then:

```bash
docker compose up --build
```

In this mode each service gets its own database, created by Flyway migrations in `*/src/main/resources/db/`. Those migrations were verified by booting each service against an empty database; the full Compose stack itself was not run here because Docker is not installed on the development machine.

## Tests

```bash
mvn clean test
```

```bash
npm --prefix ecogrid-frontend test
```

```bash
python3 scripts/e2e_trading_flow.py
```

The backend tests need the local `ecogrid_p2p` database (some tests boot the full Spring context against it). The last command runs 45 live checks against a running stack. Latest run: [docs/evidence/e2e-trading-flow-2026-11-28.txt](docs/evidence/e2e-trading-flow-2026-11-28.txt). CI runs the same backend and frontend checks on every push: [.github/workflows/ci.yml](.github/workflows/ci.yml).

## Documentation

- [Architecture and diagrams](docs/ARCHITECTURE.md)
- [API reference](docs/REVIEW2_API_REFERENCE.md); live, always-current docs in Swagger UI at http://localhost:8080/swagger-ui.html
- [Latest end-to-end run](docs/evidence/e2e-trading-flow-2026-11-28.txt)

The other `docs/REVIEW2_*.md` files are the Review 2 record and are kept for history; where they disagree with the architecture doc or Swagger, those describe the current system.
