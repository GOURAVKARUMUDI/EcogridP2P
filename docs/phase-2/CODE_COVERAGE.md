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
| `api-gateway` | **91.8%** | 246 / 268 | **79.5%** | 70 / 88 |
| `telemetry-service` | **91.8%** | 224 / 244 | **82.4%** | 56 / 68 |
| `config-server` | **90.9%** | 30 / 33 | **70.0%** | 7 / 10 |
| `matching-service` | **90.1%** | 519 / 576 | **79.0%** | 188 / 238 |
| `settlement-service` | **89.7%** | 629 / 701 | **84.2%** | 123 / 146 |
| `prosumer-service` | **87.1%** | 464 / 533 | **76.9%** | 60 / 78 |
| `eureka-server` | 33.3% | 1 / 3 | — | 0 / 0 |
| **Aggregate (`coverage-report`)** | **89.6%** | **2113 / 2358** | **80.3%** | **504 / 628** |

> **Quality Target Verification:** All internal audit coverage targets were exceeded without excluding any business classes:
>
> - Aggregate line coverage: **89.6%** (target `>= 80%`)
> - `settlement-service` line coverage: **89.7%** (target `>= 85%`)
> - Aggregate branch coverage: **80.3%** (target `>= 75%`)

---

## 2. Remaining Uncovered Code Summary

1. **`eureka-server` (1/3 lines):** Only the 3-line `SpringApplication.run(...)` bootstrap class (`EurekaServerApplication.main`).
2. **Remaining ~10% lines / ~20% branches across domain services:** Primarily `main()` entry points, defensive `catch (InterruptedException)` and DB-metadata fallback exception handlers in `DatabaseIdentityInfoContributor`, and edge-case Lombok/JPA boilerplate. No production classes were excluded from JaCoCo instrumentation.

---

## 3. Regenerating Reports & CI Integration

```bash
mvn -B clean verify
open coverage-report/target/site/jacoco-aggregate/index.html
```

GitHub Actions (`.github/workflows/ci.yml`) automatically prints aggregate LINE/BRANCH coverage on every build and uploads `jacoco-coverage-reports` as a workflow artifact.
