# EcoGrid P2P — Review 2 Faculty Demonstration Guide

**Project:** EcoGrid P2P — Decentralized Renewable Energy Trading Platform  
**Target:** 40 / 40 Marks Across Rubrics 1–4  
**Audience:** Faculty Evaluators, Technical Reviewers, Academic Panel  

---

## 1. Demonstration Overview & Port Topology

EcoGrid P2P is a cloud-native microservices platform for peer-to-peer renewable energy trading. The platform runs 6 independent microservices interconnected through Netflix Eureka Service Discovery and Spring Cloud API Gateway.

```
                           +----------------------+
                           |  React + Vite UI     | (Port 5173)
                           +----------+-----------+
                                      |
                                      v
                           +----------------------+
                           |  Spring Cloud Gateway| (Port 8080)
                           +----------+-----------+
                                      |
              +-----------------------+-----------------------+
              |                       |                       |
              v                       v                       v
     +-----------------+     +-----------------+     +-----------------+
     | Prosumer Service|     | Telemetry Svc   |     | Matching Svc    |
     |   (Port 8081)   |     |   (Port 8082)   |     |   (Port 8083)   |
     +--------+--------+     +--------+--------+     +--------+--------+
              |                       |                       |
              +-----------------------+-----------------------+
                                      |
                                      v
                             +-----------------+
                             | Settlement Svc  | (Port 8084)
                             +--------+--------+
                                      |
                     +----------------+----------------+
                     |                                 |
                     v                                 v
          +--------------------+             +--------------------+
          | PostgreSQL 16 DB   |             | Eureka Discovery   |
          | (Port 5433 / 5432) |             | (Port 8761)        |
          +--------------------+             +--------------------+
```

### Port Mapping Reference
| Component | Port | Health Check URL | Description |
|---|:---:|---|---|
| **Eureka Server** | `8761` | `http://localhost:8761/actuator/health` | Central service discovery registry & dashboard |
| **API Gateway** | `8080` | `http://localhost:8080/actuator/health` | Single entry point, JWT validation, header normalization |
| **Prosumer Service** | `8081` | `http://localhost:8081/actuator/health` | User identity, authentication, profile management & audit |
| **Telemetry Service** | `8082` | `http://localhost:8082/actuator/health` | Smart meter IoT ingestion, generation/consumption tracking |
| **Matching Service** | `8083` | `http://localhost:8083/actuator/health` | Energy sell listings, double-sided order matching engine |
| **Settlement Service** | `8084` | `http://localhost:8084/actuator/health` | Cryptographic SHA-256 micro-ledger & trade finality |
| **Frontend Web App** | `5173` | `http://localhost:5173` | React 18, Vite, Tailwind CSS, Heroicons dashboard |
| **PostgreSQL Database** | `5433` | Native TCP connect | Persistent relational store (`ecogrid_p2p`) |

---

## 2. Environment Startup & Pre-Flight Check

### Step 2.1 — Start All Microservices
Run the automated startup script from the project root:
```bash
./scripts/start_services.sh
```
*Expected Output:*
```
[OK] PostgreSQL detected on port 5433.
--> Starting eureka-server (8761)...
    [OK] Eureka Server is UP!
--> Starting prosumer-service (8081)...
--> Starting telemetry-service (8082)...
--> Starting matching-service (8083)...
--> Starting settlement-service (8084)...
--> Starting api-gateway (8080)...
All services launched in background!
```

### Step 2.2 — Start the React Frontend
In a separate terminal tab:
```bash
cd ecogrid-frontend
npm run dev
```
Navigate to: `http://localhost:5173`

---

## 3. Five-Part Demonstration Script for Faculty Review

### Part 1: Service Discovery, Routing & Resilience (Rubric 1 — 10 Marks)

#### 1.1 Inspect Eureka Dashboard
Open `http://localhost:8761` in any browser.
- **Evidence:** Review the **"Instances currently registered with Eureka"** table.
- **Verification:** All 5 microservices (`API-GATEWAY`, `PROSUMER-SERVICE`, `TELEMETRY-SERVICE`, `MATCHING-SERVICE`, `SETTLEMENT-SERVICE`) appear with status `UP (1)`.

#### 1.2 Verify Gateway Dynamic Routing via Service Discovery
Execute a health ping through the Gateway's discovery-backed route:
```bash
curl -s http://localhost:8080/actuator/health | jq .
```
Expected response:
```json
{
  "status": "UP"
}
```

---

### Part 2: JWT Authentication, Gateway Security & RBAC (Rubric 2 — 10 Marks)

#### 2.1 Prosumer (Seller) Registration
```bash
curl -s -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Dr. Sarah Chen (Solar)",
    "email": "sarah.chen@ecogrid.io",
    "password": "SolarPassword123!",
    "role": "PROSUMER",
    "meterId": "MTR-SOLAR-001",
    "location": "Rooftop Zone 4A"
  }' | jq .
```
*(Note: `/api/prosumers/auth/register` is also routed identically)*

Expected response (HTTP 201 Created):
```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "prosumerId": "7b22f1c0-0000-0000-0000-000000000001",
  "name": "Dr. Sarah Chen (Solar)",
  "email": "sarah.chen@ecogrid.io",
  "role": "PROSUMER"
}
```
*Note: Record the returned token as `$SELLER_TOKEN` and ID as `$SELLER_ID`.*

#### 2.2 Buyer Registration
```bash
curl -s -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Marcus Vance (EV Hub)",
    "email": "marcus.vance@ecogrid.io",
    "password": "BuyerPassword123!",
    "role": "BUYER",
    "meterId": "MTR-EV-002",
    "location": "Commercial Park B"
  }' | jq .
```
*(Note: `/api/prosumers/auth/register` is also routed identically)*

Expected response (HTTP 201 Created):
```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "prosumerId": "e8110a34-0000-0000-0000-000000000002",
  "name": "Marcus Vance (EV Hub)",
  "email": "marcus.vance@ecogrid.io",
  "role": "BUYER"
}
```
*Note: Record the returned token as `$BUYER_TOKEN` and ID as `$BUYER_ID`.*

#### 2.3 Security Negative Test: Privilege Escalation Prevention
Attempt to register directly with role `ADMIN`:
```bash
curl -s -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Attacker",
    "email": "attacker@evil.com",
    "password": "Password123!",
    "role": "ADMIN",
    "meterId": "MTR-HACK",
    "location": "Unknown"
  }' | jq .
```
Expected response (HTTP 400 Bad Request):
```json
{
  "error": "BAD_REQUEST",
  "message": "Self-registration is restricted to PROSUMER and BUYER roles"
}
```

#### 2.4 Security Negative Test: Gateway Header Spoofing Strip
Attempt to spoof `X-Auth-Role: ADMIN` directly on the request:
```bash
curl -s -X GET http://localhost:8080/api/prosumers/admin/audit-logs \
  -H "Authorization: Bearer $BUYER_TOKEN" \
  -H "X-Auth-Role: ADMIN" | jq .
```
Expected response (HTTP 403 Forbidden):
```json
{
  "error": "FORBIDDEN",
  "message": "Requires role ADMIN"
}
```
*Proof:* The API Gateway stripped the caller's spoofed `X-Auth-Role` header and populated `X-Auth-Role: BUYER` directly from the cryptographic JWT claims.

---

### Part 3: Smart Meter IoT Telemetry Ingestion (Rubric 3 — 10 Marks)

#### 3.1 Ingest Solar Meter Reading with Net Surplus
```bash
curl -s -X POST http://localhost:8080/api/telemetry \
  -H "Authorization: Bearer $SELLER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "prosumerId": "'"$SELLER_ID"'",
    "energyProducedKwh": 50.0,
    "energyConsumedKwh": 15.0,
    "voltage": 230.1,
    "frequency": 50.02,
    "timestamp": "2026-10-29T14:30:00Z"
  }' | jq .
```
Expected response (HTTP 201 Created):
```json
{
  "telemetryId": "f901a1b2-...",
  "prosumerId": "7b22f1c0-...",
  "energyProducedKwh": 50.0,
  "energyConsumedKwh": 15.0,
  "netSurplusKwh": 35.0,
  "voltage": 230.1,
  "frequency": 50.02,
  "timestamp": "2026-10-29T14:30:00Z"
}
```
*Key Validation:* Net surplus is automatically computed as `50.0 - 15.0 = 35.0 kWh`.

#### 3.2 Negative Test: Telemetry Input Guard
Submit negative generation values:
```bash
curl -s -X POST http://localhost:8080/api/telemetry \
  -H "Authorization: Bearer $SELLER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "prosumerId": "'"$SELLER_ID"'",
    "energyProducedKwh": -10.0,
    "energyConsumedKwh": 15.0,
    "voltage": 230.1,
    "frequency": 50.0
  }' | jq .
```
Expected response: HTTP 400 Bad Request (`energyProducedKwh must be non-negative`).

---

### Part 4: Marketplace Listings, Concurrency & Order Matching (Rubric 3 — 10 Marks)

#### 4.1 Publish Energy Sell Listing
```bash
curl -s -X POST http://localhost:8080/api/matching/list \
  -H "Authorization: Bearer $SELLER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "sellerId": "'"$SELLER_ID"'",
    "energyAmountKwh": 30.0,
    "pricePerKwh": 0.12,
    "durationHours": 4
  }' | jq .
```
Expected response (HTTP 201 Created):
```json
{
  "id": "4f69209a-...",
  "sellerId": "7b22f1c0-...",
  "energyAmountKwh": 30.0,
  "pricePerKwh": 0.12,
  "status": "ACTIVE"
}
```
*Note: Record the listing ID as `$LISTING_ID`.*

#### 4.2 Discover Active Listings (Cheapest-First Sort)
```bash
curl -s http://localhost:8080/api/matching/listings \
  -H "Authorization: Bearer $BUYER_TOKEN" | jq .
```
Expected response: Array of active listings ordered by `pricePerKwh ASC`.

#### 4.3 Execute Double-Sided Order Match
The EV buyer matches 20.0 kWh of the 30.0 kWh listing (partial fill):
```bash
curl -s -X POST http://localhost:8080/api/matching/match \
  -H "Authorization: Bearer $BUYER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "buyerId": "'"$BUYER_ID"'",
    "listingId": "'"$LISTING_ID"'",
    "energyAmountKwh": 20.0,
    "maxPricePerKwh": 0.15
  }' | jq .
```
Expected response (HTTP 200 OK):
```json
{
  "tradeId": "9a38f0d1-...",
  "buyerId": "e8110a34-...",
  "sellerId": "7b22f1c0-...",
  "energyAmountKwh": 20.0,
  "pricePerKwh": 0.12,
  "totalAmount": 2.40,
  "status": "MATCHED"
}
```
*Note: Record the trade ID as `$TRADE_ID`. Listing remaining balance is now 10.0 kWh.*

#### 4.4 Verify Trade Lifecycle State
```bash
curl -s http://localhost:8080/api/matching/trades/$TRADE_ID \
  -H "Authorization: Bearer $BUYER_TOKEN" | jq .
```
Expected response: Trade status is `MATCHED`.

---

### Part 5: Cryptographic Settlement & Micro-Ledger Verification (Rubric 4 — 10 Marks)

#### 5.1 Execute Trade Settlement
```bash
curl -s -X POST http://localhost:8080/api/settlement \
  -H "Authorization: Bearer $BUYER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "tradeId": "'"$TRADE_ID"'",
    "buyerId": "'"$BUYER_ID"'",
    "sellerId": "'"$SELLER_ID"'",
    "energyAmountKwh": 20.0,
    "pricePerKwh": 0.12,
    "totalAmount": 2.40
  }' | jq .
```
Expected response (HTTP 201 Created):
```json
{
  "settlementId": "d1008f52-...",
  "tradeId": "9a38f0d1-...",
  "status": "SETTLED",
  "transactionHash": "a6d3bf8e414ca2b0124707df194b6d5102f8319e34dc387431f41508db289947",
  "completedAt": "2026-10-29T14:35:10Z"
}
```
*Note: Record the settlement ID as `$SETTLEMENT_ID`.*

#### 5.2 Micro-Ledger SHA-256 Cryptographic Verification
Verify that the recorded settlement hash is cryptographically immutable and valid:
```bash
curl -s http://localhost:8080/api/settlement/$SETTLEMENT_ID/verify \
  -H "Authorization: Bearer $BUYER_TOKEN" | jq .
```
Expected response (HTTP 200 OK):
```json
{
  "settlementId": "d1008f52-...",
  "valid": true,
  "computedHash": "a6d3bf8e414ca2b0124707df194b6d5102f8319e34dc387431f41508db289947",
  "storedHash": "a6d3bf8e414ca2b0124707df194b6d5102f8319e34dc387431f41508db289947"
}
```
> **Academic Note on Architecture:** As detailed in `docs/REVIEW2_BASELINE.md`, the platform utilizes a single-writer SHA-256 micro-ledger stored in PostgreSQL with cryptographic hash chaining and deterministic digest recomputation. This provides verifiable data integrity without introducing the latency, token costs, or environmental footprint of a proof-of-work/stake public blockchain.

#### 5.3 Duplicate Settlement Protection (Idempotency Guard)
Attempt to settle the same trade a second time:
```bash
curl -s -X POST http://localhost:8080/api/settlement \
  -H "Authorization: Bearer $BUYER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "tradeId": "'"$TRADE_ID"'",
    "buyerId": "'"$BUYER_ID"'",
    "sellerId": "'"$SELLER_ID"'",
    "energyAmountKwh": 20.0,
    "pricePerKwh": 0.12,
    "totalAmount": 2.40
  }' | jq .
```
Expected response (HTTP 409 Conflict):
```json
{
  "error": "CONFLICT",
  "message": "Trade has already been settled"
}
```

---

## 4. Automated Execution Option

If the evaluator prefers an end-to-end automated demonstration, execute:
```bash
python3 scripts/e2e_acceptance_scenario.py
```
This runs the full 16-step peer-to-peer trading scenario in under 4 seconds, outputting color-coded step-by-step verification proofs.

---

## 5. Teardown
When the evaluation session is complete, cleanly stop all background services:
```bash
./scripts/stop_services.sh
```

