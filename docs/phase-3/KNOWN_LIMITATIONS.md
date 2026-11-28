# EcoGrid P2P — Known Limitations & Scope Boundaries (Phase 3)

1. **Live GCP Provisioning Pending Plan Approval:** Google Cloud Terraform configuration (`infrastructure/terraform/`) and `compose.prod.yaml` are implemented and validated; `terraform apply` awaits explicit plan approval before provisioning resources against GCP trial credits.
2. **Simulated Financial & Energy Boundary:** INR wallets (`wallets`, `wallet_transactions`), SHA-256 settlement hashes, and smart-meter telemetry readings are software-simulated for this academic prototype; no real payment processor or physical grid hardware is connected.
3. **Single-Host Production Architecture:** `compose.prod.yaml` and GCP Terraform deploy all containers onto one Compute Engine VM (`e2-standard-2`). This preserves logical microservice boundaries while keeping academic cloud usage well within GCP trial credits, but does not provide multi-zone high availability or automatic horizontal failover.
4. **Single-Instance In-Memory Rate Limiter:** `RateLimitingFilter` tracks per-IP quotas in a bounded `ConcurrentHashMap`. Multi-replica deployments would require externalizing counters to Redis.
5. **No Energy-Source Classification:** `energy_listings` does not store generation source type (solar/wind/hydro), so a `RENEWABLE_PREFERENCE` strategy and carbon-offset claims are intentionally omitted rather than fabricated.
6. **Branch Coverage Target:** JaCoCo aggregate line coverage reached **90.6%** (exceeding the 90% target), while aggregate branch coverage is **81.1%** (up from 80.3%; below the 85% aspirational target).
7. **Legacy Seeded Settlement Records:** Five historical October 2026 seeded settlements from Phase 2 remain untouched as required.
