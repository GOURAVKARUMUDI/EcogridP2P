# EcoGrid P2P — Final Review Evidence (Phase 3)

**Live application:** https://ecogrid-p2p-gourav.southindia.cloudapp.azure.com
**Repository / branch:** https://github.com/GOURAVKARUMUDI/EcogridP2P — `phase3_master_implementation`
**Cloud:** Microsoft Azure Free Trial (spending limit On), South India, resource group `ecogrid-p2p-rg`

All items below were produced from the running system; nothing is mocked or staged.

## 1. Cloud deployment and infrastructure

| Evidence | Where |
| --- | --- |
| Terraform source (AzureRM) | `infrastructure/terraform/*.tf`, `cloud-init.yaml.tpl` |
| Terraform plan / apply | fresh plan `10 to add, 0 to change, 0 to destroy`; apply `10 added, 0 changed, 0 destroyed` (102 s); `terraform state list` shows the 10 resources |
| Azure resources | RG `ecogrid-p2p-rg`, VNet `ecogrid-p2p-vnet`, subnet, NSG `ecogrid-p2p-nsg`, static IP `20.219.110.32` + DNS label, NIC, VM `ecogrid-p2p-vm` (`Standard_D2as_v5`), 32 GiB OS disk, 32 GiB data disk |
| Docker | 10 containers healthy on the VM (`docker compose -f compose.prod.yaml ps`), images built on the VM from the cloned commit |
| HTTPS | Let's Encrypt certificate for `ecogrid-p2p-gourav.southindia.cloudapp.azure.com`, auto-renewal timer |
| Persistence | data survived container restarts and a full VM reboot (see TEST_RESULTS §4) |
| Details | [AZURE_DEPLOYMENT.md](AZURE_DEPLOYMENT.md) |

## 2. Screenshots of the live site (`docs/evidence/azure/`)

| File | Shows |
| --- | --- |
| `01-homepage-https.png` | Landing page served over HTTPS from Azure |
| `02-login.png` | Login page |
| `03-buyer-dashboard.png` | Authenticated buyer dashboard (JWT) |
| `04-marketplace.png` | Live energy listings from PostgreSQL |
| `05-optimizer-lowest-cost.png` | Smart Energy Optimizer: LOWEST_COST multi-seller plan with explanation |
| `06-optimizer-balanced.png` | Smart Energy Optimizer: BALANCED strategy |
| `07-swagger-via-gateway.png` | OpenAPI docs routed through Nginx and the API Gateway |

## 3. Testing

| Suite | Result |
| --- | --- |
| Backend (JUnit 5, Mockito, MockMvc, 14 Spring Cloud Contracts) | 293 / 293 |
| JaCoCo aggregate | 90.6 % line, 81.1 % branch |
| Frontend unit tests | 22 / 22; ESLint 0 errors |
| Playwright E2E against the Azure URL | 7 / 7 |
| Live trading flow against the Azure URL | 42 / 42 |
| Live optimizer / atomicity / concurrency suite against the Azure URL | 14 / 15 (rate-limit check: timing artefact of the script over WAN; limiter re-verified directly: 30 allowed, rest 429) |
| GitHub Actions | `CI` workflow green on the pushed Azure commits (backend, frontend, E2E, Docker Compose + Terraform validation) |

Full numbers: [TEST_RESULTS.md](TEST_RESULTS.md).

## 4. Rubric mapping (self-assessment, final marks are the faculty's)

| Criterion | Evidence |
| --- | --- |
| Project implementation & functionality | 9 application containers (frontend, gateway, Eureka, Config, prosumer, matching, telemetry, settlement, PostgreSQL) working end-to-end on the public URL |
| Innovative feature | Smart Energy Optimizer (3 strategies, multi-seller allocation, budget/price caps, explanations, atomic idempotent execution), verified live |
| Code quality, testing & validation | suites above, CI, coverage |
| Cloud deployment & infrastructure | Azure + Terraform (10 resources) + Docker Compose + HTTPS public URL |
| Demonstration, GitHub & viva | [DEMONSTRATION_GUIDE.md](DEMONSTRATION_GUIDE.md), [VIVA_PREPARATION.md](VIVA_PREPARATION.md), this repository |

## 5. Known limitations
- Single VM: no high availability; a VM outage takes the site down until it restarts (auto-start verified).
- Hosting time is bounded by the Free Trial credit and its expiry (≈ $3.17/day).
- Seeded demo accounts use a published password; data is synthetic.
- Wallets, energy transfer and telemetry are simulations.
- Swagger UI's generated *Servers* entry shows the internal Docker address, so "Try it out" from the public page does not reach the service; use the public `/api/**` routes (e.g. with curl or the frontend) instead.
