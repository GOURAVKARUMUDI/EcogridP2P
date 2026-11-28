# JaCoCo Code Coverage Report

**Tool:** JaCoCo `0.8.12` (`jacoco-maven-plugin` configured in root `pom.xml` + `coverage-report/pom.xml`)  
**Measurement Date:** 2026-11-28 (`mvn -B clean verify`)  
**Report Locations:**

- Aggregate HTML: `coverage-report/target/site/jacoco-aggregate/index.html`
- Aggregate XML: `coverage-report/target/site/jacoco-aggregate/jacoco.xml`
- Per-module HTML & XML: `<module>/target/site/jacoco/index.html` and `jacoco.xml`

---

## 1. Measured Coverage by Module

| Module | Line Coverage | Lines (Covered / Total) | Branch Coverage | Branches (Covered / Total) |
| --- | ---: | ---: | ---: | ---: |
| `config-server` | **90.9%** | 30 / 33 | **70.0%** | 7 / 10 |
| `prosumer-service` | **86.4%** | 458 / 530 | **71.6%** | 53 / 74 |
| `api-gateway` | **86.1%** | 229 / 266 | **56.0%** | 47 / 84 |
| `matching-service` | **85.1%** | 487 / 572 | **66.2%** | 155 / 234 |
| `telemetry-service` | **82.5%** | 198 / 240 | **56.2%** | 36 / 64 |
| `settlement-service` | **76.0%** | 530 / 697 | **54.9%** | 78 / 142 |
| `eureka-server` | 33.3% | 1 / 3 | — | 0 / 0 |
| **Aggregate (`coverage-report`)** | **82.6%** | **1933 / 2341** | **61.8%** | **376 / 608** |

> **Note:** The 80% line coverage target is an internal engineering quality goal (not an official university mandate). Aggregate line coverage (**82.6%**) and 5 of 6 application modules exceed 82%.

---

## 2. Explanation of Remaining Uncovered Gaps

1. **`eureka-server` (1/3 lines):** Contains only the 3-line `SpringApplication.run(...)` bootstrap class (`EurekaServerApplication.main`).
2. **`settlement-service` (76.0% line):** Remaining uncovered lines are primarily:
   - Unreachable/rare defensive catch branches in `SettlementTransactionHelper` (legacy non-outbox settlement retry paths),
   - `DatabaseIdentityInfoContributor` exception fallback path,
   - `SettlementController` error delegation branches and `WalletTransaction` JPA entity boilerplate getters.
3. **Branch coverage (61.8% aggregate):** Mainly driven by defensive null/edge checks in `AccessGuard`, `JwtAuthorizationFilter.TrustedHeadersRequest` header enumeration branches, and Spring Boot `main()` entry points. No business classes were excluded to artificially inflate numbers.

---

## 3. Regenerating Reports & CI Integration

```bash
mvn -B clean verify
open coverage-report/target/site/jacoco-aggregate/index.html
```

GitHub Actions (`.github/workflows/ci.yml`) automatically prints aggregate LINE/BRANCH coverage on every build and uploads `jacoco-coverage-reports` as a workflow artifact.
