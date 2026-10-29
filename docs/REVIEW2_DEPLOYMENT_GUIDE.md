# EcoGrid P2P — Review 2 Deployment & Orchestration Guide

**Project:** EcoGrid P2P Microservices Platform  
**Target Environments:** Local Hybrid (Native + PostgreSQL), Docker Compose, and Cloud Staging (Render + Vercel / AWS ECS)

---

## 1. Environment Profiles & Configuration Matrix

EcoGrid P2P adopts Spring 3 profile-driven configuration. Sensitive secrets (JWT signature keys, DB credentials, inter-service tokens) must be supplied via environment variables in production and never committed to source control.

| Environment Variable | Description | Default (Local Dev) | Staging / Production Rule |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Active Spring profile | `default` | Set to `docker` or `prod` |
| `SPRING_DATASOURCE_URL` | PostgreSQL JDBC Connection URL | `jdbc:postgresql://localhost:5433/ecogrid_p2p` | Production JDBC endpoint with SSL enabled (`sslmode=require`) |
| `SPRING_DATASOURCE_USERNAME` | Database username | `postgres` | Least-privileged user per service or application role |
| `SPRING_DATASOURCE_PASSWORD` | Database password | `root` | Strong random secret (minimum 16 chars) |
| `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` | Eureka Registry discovery endpoint | `http://localhost:8761/eureka/` | `http://eureka-server:8761/eureka/` (Docker) or Cloud Registry |
| `ECOGRID_JWT_SECRET` | HMAC-SHA256 signing key | *(32+ byte dev secret)* | **MANDATORY**: Min 256 bits (32 bytes). Gateway and Prosumer fail fast if invalid |
| `ECOGRID_JWT_EXPIRATION_MS` | JWT validity duration (ms) | `86400000` (24h) | Recommended: 3600000 (1h) in high-security production |
| `ECOGRID_INTERNAL_TOKEN` | Inter-service shared secret | *(dev secret)* | Cryptographically random UUID or SHA-256 token |
| `VITE_API_URL` | Frontend API Gateway URL | `http://localhost:8080` | Fully qualified staging/production Gateway URL |

---

## 2. Local Multi-Service Execution (Native)

### Prerequisites:
- Java 17+ (JDK 21 tested and verified)
- Maven 3.9+
- Node.js 20+ & npm 10+
- PostgreSQL 16 running on port 5433 (or port 5432)

### Automated Launch:
```bash
# Start all microservices in background with health polling
./scripts/start_services.sh

# Start the frontend
cd ecogrid-frontend
npm run dev

# Run automated 16-step validation
python3 scripts/e2e_acceptance_scenario.py

# Terminate all services when finished
./scripts/stop_services.sh
```

---

## 3. Docker Compose Orchestration

The root `docker-compose.yml` orchestrates all 6 services plus PostgreSQL 16 on an isolated bridge network (`ecogrid-network`).

```yaml
version: '3.8'

services:
  postgres:
    image: postgres:16-alpine
    container_name: ecogrid-postgres
    environment:
      POSTGRES_DB: ecogrid_p2p
      POSTGRES_USER: postgres
      POSTGRES_PASSWORD: root
    ports:
      - "5432:5432"
    volumes:
      - pgdata:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U postgres -d ecogrid_p2p"]
      interval: 5s
      timeout: 5s
      retries: 5

  eureka-server:
    build:
      context: ./eureka-server
    container_name: ecogrid-eureka
    ports:
      - "8761:8761"
    environment:
      - SPRING_PROFILES_ACTIVE=docker
    healthcheck:
      test: ["CMD-SHELL", "wget -qO- http://localhost:8761/actuator/health | grep UP || exit 1"]
      interval: 10s
      timeout: 5s
      retries: 5

  api-gateway:
    build:
      context: ./api-gateway
    container_name: ecogrid-gateway
    ports:
      - "8080:8080"
    depends_on:
      eureka-server:
        condition: service_healthy
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - EUREKA_CLIENT_SERVICEURL_DEFAULTZONE=http://eureka-server:8761/eureka/

  prosumer-service:
    build:
      context: ./prosumer-service
    depends_on:
      postgres:
        condition: service_healthy
      eureka-server:
        condition: service_healthy
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/ecogrid_p2p
      - EUREKA_CLIENT_SERVICEURL_DEFAULTZONE=http://eureka-server:8761/eureka/

  telemetry-service:
    build:
      context: ./telemetry-service
    depends_on:
      postgres:
        condition: service_healthy
      eureka-server:
        condition: service_healthy
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/ecogrid_p2p
      - EUREKA_CLIENT_SERVICEURL_DEFAULTZONE=http://eureka-server:8761/eureka/

  matching-service:
    build:
      context: ./matching-service
    depends_on:
      postgres:
        condition: service_healthy
      eureka-server:
        condition: service_healthy
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/ecogrid_p2p
      - EUREKA_CLIENT_SERVICEURL_DEFAULTZONE=http://eureka-server:8761/eureka/

  settlement-service:
    build:
      context: ./settlement-service
    depends_on:
      postgres:
        condition: service_healthy
      eureka-server:
        condition: service_healthy
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/ecogrid_p2p
      - EUREKA_CLIENT_SERVICEURL_DEFAULTZONE=http://eureka-server:8761/eureka/

volumes:
  pgdata:
```

### Docker Compose Commands:
```bash
# Build and launch complete container fleet
docker compose up -d --build

# Inspect operational logs
docker compose logs -f

# Verify service health status
docker compose ps

# Tear down containers and volumes
docker compose down -v
```

---

## 4. Cloud Staging Architecture (Render / Vercel / Managed DB)

For production or cloud evaluation:

### 4.1 Backend (Render / AWS ECS):
- Deploy `eureka-server` as a private web service on port 8761.
- Deploy business services (`prosumer`, `telemetry`, `matching`, `settlement`) as private web services.
- Deploy `api-gateway` as a public web service listening on port 8080 (or 443 with TLS termination).
- Set `ECOGRID_JWT_SECRET` as a 256-bit secure secret across `api-gateway` and `prosumer-service`.
- Point all services to a managed PostgreSQL cluster (e.g., Supabase / Neon / AWS RDS).

### 4.2 Frontend (Vercel):
- Connect the Git repository to Vercel.
- Configure root directory: `ecogrid-frontend`.
- Set Environment Variable:
  - `VITE_API_URL`: `https://api-gateway-ecogrid.onrender.com`
- Build command: `npm run build`
- Output directory: `dist`

