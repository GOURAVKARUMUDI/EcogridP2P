# EcoGrid P2P — Local Docker Deployment Guide

**Deployment Scope:** Complete local containerized deployment on macOS (Apple Silicon `arm64`) / Linux using Docker Compose. Cloud deployment is explicitly excluded from the final scope (₹0 expenditure).

---

## 1. Prerequisites
- Docker Desktop (`>= 24.0`, verified on Docker `29.9.3`) with at least **6 GiB RAM** allocated to Docker Desktop.
- Copy `.env.example` to `.env` (`chmod 600 .env`) and fill in strong local values (`DB_PASSWORD` >= 12B, `CONFIG_SERVER_PASSWORD` >= 12B, `JWT_SECRET` >= 32B, `INTERNAL_SERVICE_TOKEN` >= 24B). Never commit `.env`.

---

## 2. Option A — Unified Local Production Stack (Recommended, Single Origin via Nginx)

Exposes **only** the Nginx reverse proxy (`ecogrid-reverse-proxy`); PostgreSQL, Config Server, Eureka, and all microservices stay strictly isolated on the private `ecogrid-internal` Docker bridge network.

```bash
# In .env, set:
#   HTTP_PORT=8088
#   VITE_API_BASE_URL=
#   CORS_ALLOWED_ORIGINS=http://localhost:8088,http://127.0.0.1:8088

docker compose -f compose.prod.yaml up -d --build --wait
```

- **Working Local Application URL:** `http://localhost:8088` *(local demonstration URL — not cloud-hosted)*
- **Unified Swagger UI:** `http://localhost:8088/swagger-ui.html`
- **Health Check:** `http://localhost:8088/healthz` and `http://localhost:8088/actuator/health`

### Shutdown (Preserving PostgreSQL Data)
```bash
docker compose -f compose.prod.yaml down
```

---

## 3. Option B — Standard Local Compose (`docker-compose.yml`)

```bash
docker compose up -d --build --wait
# Or via helper script:
bash scripts/docker_up.sh
```

- **React Frontend:** `http://localhost:4173`
- **API Gateway:** `http://localhost:8080`
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **Eureka Dashboard:** `http://localhost:8761`

### Shutdown
```bash
docker compose down
```

---

## 4. Operational Commands
- **Check Container Health:** `docker compose -f compose.prod.yaml ps`
- **Stream Logs:** `docker compose -f compose.prod.yaml logs -f api-gateway matching-service`
- **Resource Monitor:** `docker stats --no-stream`
- **PostgreSQL Backup:** `docker exec ecogrid-postgres pg_dumpall -U ecogrid > backup_$(date +%F).sql`
