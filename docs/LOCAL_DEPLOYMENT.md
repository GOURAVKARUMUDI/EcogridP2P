# EcoGrid P2P — Local Docker Deployment Guide

**Deployment Scope:** Local containerized run on macOS (Apple Silicon `arm64`) / Linux for development and offline demos. The public deployment runs on Azure; see [AZURE_DEPLOYMENT.md](AZURE_DEPLOYMENT.md).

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
#   HTTPS_PORT=8443
#   VITE_API_BASE_URL=
#   CORS_ALLOWED_ORIGINS=https://localhost:8443

bash scripts/deploy/tls_bootstrap.sh placeholder localhost   # self-signed cert so nginx can start
docker compose -f compose.prod.yaml up -d --build --wait
```

- **Local Application URL:** `https://localhost:8443` (accept the self-signed placeholder certificate; plain HTTP redirects to HTTPS)
- **Unified Swagger UI:** `https://localhost:8443/swagger-ui.html`
- **Health Check:** `http://localhost:8088/healthz` and `https://localhost:8443/actuator/health`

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
