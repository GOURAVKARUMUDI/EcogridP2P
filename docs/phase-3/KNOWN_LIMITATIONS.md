# EcoGrid P2P — Known Limitations & Scope Boundaries (Phase 3)

1. **Live Cloud Provisioning Pending Approval:** AWS Terraform configuration (`infrastructure/terraform/`) and `compose.prod.yaml` are implemented and validated, but `terraform apply` has not been run yet because provisioning billable AWS resources (~\$36–\$38/month for `t3.medium` 24/7) requires explicit user cost approval and AWS credentials.
2. **Simulated Financial & Energy Boundary:** INR wallets (`wallets`, `wallet_transactions`), SHA-256 settlement hashes, and smart-meter telemetry readings are software-simulated for this academic prototype; no real payment processor or physical grid hardware is connected.
3. **Single-Host Production Architecture:** `compose.prod.yaml` and AWS Terraform deploy all containers onto one EC2 host. This preserves logical microservice boundaries while keeping academic cloud costs low, but does not provide multi-AZ high availability or automatic horizontal failover.
4. **Single-Instance In-Memory Rate Limiter:** `RateLimitingFilter` tracks per-IP quotas in a bounded `ConcurrentHashMap`. Multi-replica deployments would require externalizing counters to Redis.
5. **No Energy-Source Classification:** `energy_listings` does not store generation source type (solar/wind/hydro), so a `RENEWABLE_PREFERENCE` strategy and carbon-offset claims are intentionally omitted rather than fabricated.
6. **Frontend Moderate Advisories:** `npm audit` shows 2 moderate transitive advisories in `react-router` v6 (0 high/critical); upgrading to v7 is a breaking major change deferred from Phase 3.
7. **Branch Coverage Target:** JaCoCo aggregate line coverage reached **90.2%** (exceeding the 90% target), while aggregate branch coverage is **79.9%** (below the 85% aspirational target).
8. **Legacy Seeded Settlement Records:** Five historical October 2026 seeded settlements from Phase 2 remain untouched as required.
