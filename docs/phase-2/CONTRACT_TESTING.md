# Consumer-Provider Contract Testing (Spring Cloud Contract)

## 1. Architecture & Why Spring Cloud Contract

EcoGrid implements genuine consumer-driven contract verification between **Matching Service (Provider)** and **Settlement Service (Consumer)** using **Spring Cloud Contract 4.1.3 / 4.1.6** (compatible with Spring Boot 3.3.4 / Spring Cloud 2023.0.3 / Java 17–21).

Unlike static JSON examples, Spring Cloud Contract guarantees both sides compile and execute against the exact same machine-verifiable specification during every `mvn clean verify` and CI run:

1. **Provider (`matching-service`):** `spring-cloud-contract-maven-plugin` generates real JUnit 5 tests (`com.ecogrid.matching.contract.SettlementTest`) extending `MatchingContractBase` — which runs against the **real** `MatchingController`, **real** `JwtAuthorizationFilter`, **real** `GlobalExceptionHandler`, and **real** `TradeService` state machine — and packages verified WireMock stubs into `matching-service-1.0.0-stubs.jar`.
2. **Consumer (`settlement-service`):** `MatchingServiceContractConsumerTest` uses `@AutoConfigureStubRunner(ids = "com.ecogrid:matching-service:1.0.0:stubs:0", stubsMode = CLASSPATH)` to launch the provider-verified stub JAR on a random port and drives the **real** `MatchingServiceClient` (with `LoadBalancerConfig`'s `JdkClientHttpRequestFactory`) against it.

---

## 2. Verified Contract Scenarios (7 Provider + 7 Consumer = 14 Tests)

| # | Contract File (`matching-service/src/test/resources/contracts/settlement/`) | Method & Path | Auth Header | Expected Status & Contract Assertions |
| --- | --- | --- | --- | --- |
| 1 | `shouldReturnTradeByIdForInternalCaller.groovy` | `GET /api/matching/trades/{id}` | `X-Internal-Token` | `200 OK` — full `TradeResponse` schema (`tradeId`, `listingId`, `sellerId`, `buyerId`, `energyAmount`, `clearingPrice`, `tradeStatus`) |
| 2 | `shouldReturn404WhenTradeNotFound.groovy` | `GET /api/matching/trades/{missingId}` | `X-Internal-Token` | `404 Not Found` (`TRADE_NOT_FOUND`) -> consumer throws `TradeNotFoundException` |
| 3 | `shouldRejectUnauthorizedCallWithoutToken.groovy` | `GET /api/matching/trades/{id}` | None | `401 Unauthorized` (`AUTH_HEADER_MISSING`) |
| 4 | `shouldTransitionTradeToSettlingForInternalCaller.groovy` | `PATCH /api/matching/trades/{id}/status` | `X-Internal-Token` | `200 OK` — `{"tradeStatus":"SETTLING"}` |
| 5 | `shouldTransitionTradeToSettledForInternalCaller.groovy` | `PATCH /api/matching/trades/{id}/status` | `X-Internal-Token` | `200 OK` — `{"tradeStatus":"SETTLED"}` |
| 6 | `shouldRejectExternalCallerMarkingTradeSettled.groovy` | `PATCH /api/matching/trades/{id}/status` | End-user `Bearer` JWT | `403 Forbidden` (`ACCESS_DENIED`) |
| 7 | `shouldReturn409OnInvalidTradeStateTransition.groovy` | `PATCH /api/matching/trades/{cancelledId}/status` | `X-Internal-Token` | `409 Conflict` (`INVALID_STATE_TRANSITION`) -> consumer throws `SettlementConflictException` |

---

## 3. Execution Command & Result

```bash
mvn -B clean verify
```

- Provider verification (`com.ecogrid.matching.contract.SettlementTest`): **7/7 PASSED**
- Consumer verification (`com.ecogrid.settlement.contract.MatchingServiceContractConsumerTest`): **7/7 PASSED**
- Integrated automatically into `.github/workflows/ci.yml` (`mvn -B clean verify`).
