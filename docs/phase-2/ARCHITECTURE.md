# EcoGrid P2P — Phase 2 Architecture

## 1. System Overview

EcoGrid P2P is a Spring Boot 3.3.4 / Spring Cloud 2023.0.3 microservices platform with a React 18 + TypeScript frontend for peer-to-peer renewable energy listing, order matching, simulated wallet transfers, and SHA-256 micro-ledger settlement verification.

> **Simulation Boundary:** Energy delivery ("transfer"), INR wallet balances (`simulated: true`), and the SHA-256 micro-ledger are software simulations persisted in PostgreSQL — no physical electricity dispatch, real-money payment rails, or distributed blockchain network are connected.

---

## 2. System Architecture Diagram

```mermaid
flowchart TB
    Browser["React + TypeScript SPA\n(Vite :5173 / Nginx :4173)"]
    Gateway["API Gateway :8080\nJWT Filter · CORS · CorrelationId · SecurityHeaders · Swagger UI"]
    Config["Spring Cloud Config Server :8888\nNative Config Repo · Basic Auth"]
    Eureka["Netflix Eureka Server :8761\nService Registry & Discovery"]

    Prosumer["Prosumer Service :8081\nAuth, BCrypt, JWT Issuance, Profiles, Audit Logs"]
    Telemetry["Telemetry Service :8082\nSmart-Meter Generation/Consumption, Net Surplus"]
    Matching["Matching Service :8083 (+ Replica :8093)\nListings, Price-Time Clearing, Trade State Machine"]
    Settlement["Settlement Service :8084\nSimulated Wallet, SHA-256 Micro-Ledger, Outbox Relay"]

    PG[("PostgreSQL 16/18\n(Local: ecogrid_p2p / Docker: 4 DBs / Supabase)")]

    Browser -->|HTTPS/HTTP + Bearer JWT| Gateway
    Gateway -->|lb://PROSUMER-SERVICE| Prosumer
    Gateway -->|lb://TELEMETRY-SERVICE| Telemetry
    Gateway -->|lb://MATCHING-SERVICE| Matching
    Gateway -->|lb://SETTLEMENT-SERVICE| Settlement

    Config -.->|Centralized non-sensitive config| Gateway
    Config -.->|Centralized non-sensitive config| Prosumer
    Config -.->|Centralized non-sensitive config| Telemetry
    Config -.->|Centralized non-sensitive config| Matching
    Config -.->|Centralized non-sensitive config| Settlement

    Gateway <-->|Discovery & Heartbeats| Eureka
    Prosumer -->|Register| Eureka
    Telemetry -->|Register| Eureka
    Matching -->|Register| Eureka
    Settlement -->|Register| Eureka

    Settlement <-->|lb://MATCHING-SERVICE & lb://SETTLEMENT-SERVICE\nX-Internal-Token + X-Correlation-Id| Matching

    Prosumer --> PG
    Telemetry --> PG
    Matching --> PG
    Settlement --> PG
```

---

## 3. Service Port & Ownership Matrix

| Service / Module | Port | Responsibility | Owned Tables |
| --- | ---: | --- | --- |
| `config-server` | 8888 | Centralized non-sensitive configuration (`native` repo, HTTP Basic Auth) | None |
| `eureka-server` | 8761 | Service registry and dynamic discovery | None |
| `api-gateway` | 8080 | Edge routing (`lb://`), JWT validation, CORS, correlation ID, security headers, Swagger aggregation | None |
| `prosumer-service` | 8081 | Registration, login (BCrypt + HS256 JWT), profiles, admin user CRUD, audit logs | `prosumers`, `audit_logs` |
| `telemetry-service` | 8082 | Meter telemetry submission, net surplus calculation, historical feed | `telemetry` |
| `matching-service` | 8083 | Sell listings, double-auction matching (`FOR UPDATE`), trade lifecycle, stale `SETTLING` sweep | `energy_listings`, `trades` |
| `settlement-service` | 8084 | Server-computed settlement, simulated INR wallet, SHA-256 micro-ledger, transactional outbox | `settlements`, `wallets`, `wallet_transactions`, `settlement_outbox` |
| `ecogrid-frontend` | 5173 (dev) / 4173 (Docker) | Role-based SPA (`ADMIN`, `OPERATOR`, `PROSUMER`, `BUYER`) | None (API-backed) |

---

## 4. Deployment Diagram

```mermaid
flowchart LR
    subgraph Client
        U["Browser (Chrome/Safari)"]
    end

    subgraph Edge["Docker Network: ecogrid-net / Localhost"]
        FE["ecogrid-frontend\n:5173 / :4173"]
        GW["api-gateway\n:8080 (Public Entry)"]
        CS["config-server\n:8888 (127.0.0.1 / Internal)"]
        EU["eureka-server\n:8761 (127.0.0.1 / Internal)"]
        PS["prosumer-service :8081"]
        TS["telemetry-service :8082"]
        MS["matching-service :8083..N"]
        SS["settlement-service :8084"]
        DB[("PostgreSQL :5432\n(Persistent Volume pgdata)")]
    end

    U --> FE
    FE --> GW
    GW --> PS & TS & MS & SS
    CS -.-> GW & PS & TS & MS & SS
    EU -.-> GW & PS & TS & MS & SS
    PS & TS & MS & SS --> DB
```
