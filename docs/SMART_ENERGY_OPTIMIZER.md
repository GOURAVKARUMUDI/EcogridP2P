# EcoGrid Smart Energy Optimizer — Phase 3 Innovation

**Backend:** `matching-service` (`EnergyRecommendationService`, `RecommendationController`, DTOs, `StaleRecommendationException`)  
**Frontend:** `ecogrid-frontend/src/pages/buyer/BuyerOptimizerPage.tsx` (`/buyer/optimizer` and `/prosumer/optimizer`)

## 1. Business Value & Differentiation
Phase 2 `MatchingEngine.match()` filled at most one listing per buy order with no budget ceiling or explanation. The **Smart Energy Optimizer** enables buyers and prosumers to submit an energy requirement (kWh), optional `maxPricePerUnit` (INR/kWh), optional `maxTotalBudget` (INR), and an optimization strategy, receiving an explainable **multi-seller purchase plan** that can be executed atomically in one click.

## 2. Deterministic Strategies & Complexity ($O(N \log N)$)
1. **`LOWEST_COST`:** Greedy lowest-unit-price allocation (`pricePerUnit ASC, createdAt ASC, listingId ASC`), optimal for divisible linear-priced offers.
2. **`BEST_AVAILABILITY`:** Minimizes seller fragmentation by preferring single-fill offers (`availableAmount >= requestedEnergy` within budget), else largest-available-first.
3. **`BALANCED`:** Weighted normalized score $S_i = 0.60 \cdot P_i + 0.40 \cdot A_i$ (`BigDecimal` scale 4) combining unit price competitiveness and capped supply adequacy.

## 3. Atomic Execution, Concurrency & Limitations
- **Atomic Revalidation:** `POST /api/matching/recommendations/execute` locks all target `listingId` rows in ascending UUID order (`SELECT ... FOR UPDATE`), revalidates status, expiry, non-self ownership, `currentPrice <= expectedPricePerUnit`, available kWh, and `maxTotalBudget`. Any drift throws `HTTP 409 STALE_RECOMMENDATION` and rolls back the entire transaction.
- **Simulated Data Boundary:** All energy offers, prices, and cost estimates reflect database listings in this academic prototype and do not represent real-world utility bill savings or physical grid dispatch.
- **Omitted Unbacked Attributes:** Because `energy_listings` does not store generation source type (solar/wind), a `RENEWABLE_PREFERENCE` strategy and carbon-offset claims are intentionally omitted rather than fabricated.
