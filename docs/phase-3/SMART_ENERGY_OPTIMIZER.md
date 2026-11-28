# EcoGrid Smart Energy Optimizer — Phase 3 Innovation Specification

**Module:** `matching-service` (`com.ecogrid.matching.service.EnergyRecommendationService`, `com.ecogrid.matching.controller.RecommendationController`)  
**Frontend:** `ecogrid-frontend/src/pages/buyer/BuyerOptimizerPage.tsx` (`/buyer/optimizer`, `/prosumer/optimizer`)  
**Currency & Units:** INR (`₹`, scale 2 `HALF_UP`), Energy (`kWh`, scale 3), Price (`INR/kWh`, scale 4)

---

## 1. Problem Statement & Distinction from Existing Matching

In Phase 2, `MatchingEngine.match()` (`POST /api/matching/match`) filled a buy order from **at most one listing per call** using strict price-time priority (`pricePerUnit ASC, createdAt ASC`). Buyers with larger requirements (e.g., 20 kWh across multiple small prosumer listings) had to manually inspect listings, estimate total cost, and issue repeated individual buy orders with no budget cap or decision transparency.

The **EcoGrid Smart Energy Optimizer** solves this by introducing:
1. **Multi-seller allocation planning** across all eligible open listings (`ACTIVE` and `PARTIALLY_FILLED`).
2. **Three deterministic optimization strategies** (`LOWEST_COST`, `BEST_AVAILABILITY`, `BALANCED`) operating strictly on verified marketplace attributes (never invented seller ratings or unsupported energy-source tags).
3. **Optional unit-price ceiling (`maxPricePerUnit`) and total-spend budget cap (`maxTotalBudget`)**.
4. **Algorithmic explainability** (per-allocation rationale + summary of excluded self/expired/over-price/over-budget offers + non-binding quote warnings).
5. **Atomic multi-seller execution (`POST /api/matching/recommendations/execute`)** with deterministic UUID-ordered `SELECT ... FOR UPDATE` pessimistic write locks, stale-quote detection (`HTTP 409 STALE_RECOMMENDATION`), and `Idempotency-Key` replay safety.

---

## 2. Optimization Algorithms & Complexity

Let $N$ be the number of open listings (`ACTIVE` or `PARTIALLY_FILLED`).

1. **Eligibility Filtering ($O(N)$):** Excludes listings with `availableAmount <= 0`, buyer's own listings (`sellerId == buyerId`), expired listings (`expiresAt < now`), and listings where `pricePerUnit > maxPricePerUnit`.
2. **Deterministic Ranking ($O(N \log N)$):**
   - **`LOWEST_COST`**: Sorts by `(pricePerUnit ASC, createdAt ASC, listingId ASC)`. Greedy allocation is mathematically optimal for divisible offers with linear pricing.
   - **`BEST_AVAILABILITY`**: Prioritizes single-fill listings (`availableAmount >= requestedEnergy` and within `maxTotalBudget`) sorted by `(pricePerUnit ASC, availableAmount DESC, createdAt ASC, listingId ASC)`. If no single offer suffices, sorts by `(availableAmount DESC, pricePerUnit ASC, createdAt ASC, listingId ASC)` to minimize trade count.
   - **`BALANCED`**: Computes normalized price competitiveness $P_i \in [0, 1]$ and capped supply adequacy $A_i = \min(\text{avail}_i, Q) / Q \in [0, 1]$, then scores $S_i = 0.60 \cdot P_i + 0.40 \cdot A_i$ (`BigDecimal`, scale 4, `HALF_UP`), sorting by `(S_i DESC, pricePerUnit ASC, createdAt ASC, listingId ASC)`.
3. **Budget-Constrained Greedy Allocation ($O(N)$):** Iterates ranked offers, allocating `min(remainingNeeded, available, maxAffordableAtRemainingBudget)` with exact `BigDecimal` arithmetic (scale 3 `DOWN` for affordable kWh, scale 2 `HALF_UP` for INR line costs).

**Overall Complexity:** $O(N \log N)$ time, $O(N)$ auxiliary space.

---

## 3. API Contract

### `POST /api/matching/recommendations/energy`
- **Authorization:** `BUYER` / `PROSUMER` (own `buyerId` only) or `ADMIN` / `OPERATOR`.
- **Rate Limit:** Dedicated API Gateway quota (`60 req/min/IP` default).
- **Request:**
  ```json
  {
    "buyerId": "00000000-0000-0000-0000-000000000001",
    "energyAmount": 20.0,
    "maxPricePerUnit": 7.00,
    "maxTotalBudget": 120.00,
    "strategy": "LOWEST_COST"
  }
  ```
- **Response (`200 OK`):** Returns `recommendationId`, `generatedAt`, `strategy`, `requestedEnergy`, `recommendedEnergy`, `unfulfilledEnergy`, `fulfillmentPercentage`, `estimatedTotalCost`, `weightedAveragePrice`, `currency`, `fullyFulfilled`, `allocations[]`, `explanations[]`, and `warnings[]`.

### `POST /api/matching/recommendations/execute`
- **Headers:** `Authorization: Bearer <jwt>`, optional `Idempotency-Key` (max 70 chars; stored as `<key>:<index>` per trade).
- **Concurrency & Stale Protection:** Locks all target `listingId` rows in ascending UUID string order to prevent deadlocks. Revalidates status, expiry, non-self ownership, `currentPrice <= expectedPricePerUnit`, `availableAmount >= energyAmount`, and `totalCost <= maxTotalBudget`. If any check fails, throws `StaleRecommendationException` (`HTTP 409 STALE_RECOMMENDATION`) and rolls back the entire transaction.

---

## 4. Sequence Diagram

```mermaid
sequenceDiagram
    actor Buyer
    participant UI as React Frontend (/buyer/optimizer)
    participant GW as API Gateway (JWT + RateLimit)
    participant MS as Matching Service (EnergyRecommendationService)
    participant DB as PostgreSQL (ecogrid_matching)

    Buyer->>UI: Enter kWh, optional maxPrice/budget, strategy
    UI->>GW: POST /api/matching/recommendations/energy
    GW->>GW: Enforce RateLimit + Validate HS256 JWT
    GW->>MS: Forward with X-Auth-Role & X-Auth-Prosumer-Id
    MS->>DB: SELECT open listings (ACTIVE, PARTIALLY_FILLED)
    MS->>MS: Filter, rank O(N log N), allocate BigDecimal, explain
    MS-->>UI: 200 OK (allocations, totalCost, explanations, warnings)
    Buyer->>UI: Click "Execute recommended plan"
    UI->>GW: POST /api/matching/recommendations/execute (Idempotency-Key)
    GW->>MS: Forward authenticated batch request
    MS->>DB: BEGIN TX -> SELECT ... FOR UPDATE (sorted listingIds)
    MS->>MS: Revalidate status, expiry, price, supply, budget
    MS->>DB: UPDATE energy_listings + INSERT trades (MATCHED) -> COMMIT
    MS-->>UI: 200 OK (created trades) or 409 STALE_RECOMMENDATION
```

---

## 5. Verification Evidence & Limitations

- **Backend Tests:** 18 new automated tests (`EnergyRecommendationServiceTest` — 13 unit tests, `RecommendationControllerTest` — 5 MockMvc tests), all **PASSING**.
- **Frontend Tests:** 5 new unit tests (`ecogrid-frontend/src/tests/optimizer.test.js`), all **PASSING**, plus `ecogrid-frontend/e2e/optimizer.spec.ts`.
- **Known Limitations:**
  - Energy source classification (solar vs. wind) is not stored on `energy_listings`; therefore, a `RENEWABLE_PREFERENCE` strategy and carbon-offset claims are intentionally omitted rather than fabricated.
  - Recommendations are non-binding quotes until executed via `/execute`.
