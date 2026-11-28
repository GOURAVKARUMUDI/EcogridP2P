#!/usr/bin/env python3
"""
EcoGrid Phase 3 — Live Pre-Deployment Verification Suite.

Tests against the running production reverse-proxy stack (default http://localhost:8088):
  1. Multi-seller Smart Energy Optimizer (LOWEST_COST, BEST_AVAILABILITY, BALANCED)
  2. Atomic multi-seller execution + Idempotency-Key replay safety
  3. Full settlement + simulated INR wallet conservation across all 3 executed trades
  4. Stale recommendation protection (price increase & supply drain -> 409)
  5. Transactional atomicity (failed 2-listing batch rolls back Listing 1 completely)
  6. Concurrent multi-seller execution in opposite listing order (deadlock & oversell check)
  7. Rate limiting behind Nginx with spoofed X-Forwarded-For headers (429 + Retry-After)
"""
import concurrent.futures
import json
import os
import sys
import time
import urllib.error
import urllib.request
import uuid
from decimal import Decimal

BASE_URL = os.environ.get("BASE_URL", "http://localhost:8088")
PASSWORD = "Phase3-Verify-2026!"
results = []


def call(method, path, body=None, token=None, headers=None):
    url = f"{BASE_URL}{path}"
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    for k, v in (headers or {}).items():
        req.add_header(k, v)
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            raw = resp.read().decode()
            try:
                parsed = json.loads(raw) if raw else None
            except ValueError:
                parsed = raw
            return resp.status, parsed, dict(resp.headers)
    except urllib.error.HTTPError as e:
        raw = e.read().decode()
        try:
            return e.code, (json.loads(raw) if raw else None), dict(e.headers)
        except ValueError:
            return e.code, raw, dict(e.headers)


def check(name, condition, detail=""):
    results.append(bool(condition))
    tag = "PASS" if condition else "FAIL"
    print(f"[{tag}] {name}{(' — ' + detail) if detail else ''}")
    return bool(condition)


def register_and_login(label, role):
    email = f"p3-{label}-{uuid.uuid4().hex[:8]}@example.com"
    s, b, _ = call("POST", "/api/auth/register", {
        "name": f"P3 {label}",
        "email": email,
        "password": PASSWORD,
        "gridNodeId": f"NODE-P3-{label.upper()}",
        "accountType": role,
    })
    if s != 201:
        raise RuntimeError(f"Register {label} failed: HTTP {s} {b}")
    s, b, _ = call("POST", "/api/auth/login", {"email": email, "password": PASSWORD})
    if s != 200 or not b or "token" not in b:
        raise RuntimeError(f"Login {label} failed: HTTP {s} {b}")
    return b["token"], b["prosumer"]["prosumerId"]


def main():
    print(f"EcoGrid Phase 3 Live Verification against {BASE_URL} ({time.strftime('%Y-%m-%d %H:%M:%S')})\n")

    # 0. Proxy & Gateway health
    s, b, _ = call("GET", "/healthz")
    check("Reverse proxy /healthz returns 200", s == 200)
    s, b, _ = call("GET", "/actuator/health")
    check("API Gateway /actuator/health via Nginx returns UP", s == 200 and isinstance(b, dict) and b.get("status") == "UP")

    # 1. Create 3 sellers and 2 buyers
    sa_tok, sa_id = register_and_login("sellerA", "PROSUMER")
    sb_tok, sb_id = register_and_login("sellerB", "PROSUMER")
    sc_tok, sc_id = register_and_login("sellerC", "PROSUMER")
    b1_tok, b1_id = register_and_login("buyer1", "BUYER")
    b2_tok, b2_id = register_and_login("buyer2", "BUYER")

    # Publish 3 ultra-cheap listings (0.04, 0.05, 0.06 INR/kWh) so they are guaranteed cheapest even with seeded data!
    s1, l1, _ = call("POST", "/api/matching/list", {"sellerId": sa_id, "energyAmount": 8.0, "pricePerUnit": 0.04}, token=sa_tok)
    s2, l2, _ = call("POST", "/api/matching/list", {"sellerId": sb_id, "energyAmount": 7.0, "pricePerUnit": 0.05}, token=sb_tok)
    s3, l3, _ = call("POST", "/api/matching/list", {"sellerId": sc_id, "energyAmount": 10.0, "pricePerUnit": 0.06}, token=sc_tok)
    check("Create 3 seller listings (8@0.04, 7@0.05, 10@0.06)", s1 == 201 and s2 == 201 and s3 == 201)

    # 2. Multi-seller Smart Energy Optimizer (LOWEST_COST) for 20 kWh
    s, rec, _ = call("POST", "/api/matching/recommendations/energy", {
        "buyerId": b1_id,
        "energyAmount": 20.0,
        "maxPricePerUnit": 0.10,
        "strategy": "LOWEST_COST",
    }, token=b1_tok)
    check(
        "Optimizer LOWEST_COST combines 3 sellers (20 kWh, ₹0.97)",
        s == 200
        and rec["fullyFulfilled"] is True
        and len(rec["allocations"]) == 3
        and Decimal(str(rec["estimatedTotalCost"])) == Decimal("0.97"),
        f"allocations={len(rec.get('allocations', []))}, cost={rec.get('estimatedTotalCost')}",
    )

    # 3. Verify BEST_AVAILABILITY & BALANCED strategies
    s_ba, rec_ba, _ = call("POST", "/api/matching/recommendations/energy", {
        "buyerId": b1_id, "energyAmount": 10.0, "maxPricePerUnit": 0.10, "strategy": "BEST_AVAILABILITY",
    }, token=b1_tok)
    check(
        "Optimizer BEST_AVAILABILITY prefers single 10 kWh offer (l3)",
        s_ba == 200 and len(rec_ba["allocations"]) == 1 and rec_ba["allocations"][0]["listingId"] == l3["listingId"],
        f"selected={rec_ba['allocations'][0]['listingId'] if rec_ba.get('allocations') else None}",
    )

    s_bal, rec_bal, _ = call("POST", "/api/matching/recommendations/energy", {
        "buyerId": b1_id, "energyAmount": 15.0, "maxPricePerUnit": 0.10, "strategy": "BALANCED",
    }, token=b1_tok)
    check("Optimizer BALANCED returns deterministic scored plan", s_bal == 200 and rec_bal["fullyFulfilled"] is True)

    # 4. Atomic multi-seller execution + Idempotency-Key replay
    idem_key = f"p3-exec-{uuid.uuid4().hex[:12]}"
    exec_payload = {
        "buyerId": b1_id,
        "maxTotalBudget": 1.00,
        "items": [
            {"listingId": a["listingId"], "energyAmount": a["allocatedEnergy"], "expectedPricePerUnit": a["pricePerUnit"]}
            for a in rec["allocations"]
        ],
    }
    s_ex, ex1, _ = call("POST", "/api/matching/recommendations/execute", exec_payload, token=b1_tok, headers={"Idempotency-Key": idem_key})
    check(
        "Atomic multi-seller execute creates 3 trades totaling 20 kWh",
        s_ex == 200 and ex1["executionCount"] == 3 and Decimal(str(ex1["totalMatchedEnergy"])) == Decimal("20.000"),
        f"trades={ex1.get('executionCount')}, energy={ex1.get('totalMatchedEnergy')}",
    )

    s_dup, ex2, _ = call("POST", "/api/matching/recommendations/execute", exec_payload, token=b1_tok, headers={"Idempotency-Key": idem_key})
    ids1 = [t["tradeId"] for t in ex1["trades"]]
    ids2 = [t["tradeId"] for t in ex2["trades"]] if isinstance(ex2, dict) and "trades" in ex2 else []
    check("Duplicate Idempotency-Key returns identical 3 trade IDs (no double reservation)", s_dup == 200 and ids1 == ids2)

    # 5. Full Settlement & Wallet Conservation across all 3 executed trades
    s_dep, _, _ = call("POST", "/api/wallet/deposit", {"amount": 50.00}, token=b1_tok)
    check("Buyer 1 deposits ₹50.00 simulated INR", s_dep == 200)

    seller_tokens = {sa_id: sa_tok, sb_id: sb_tok, sc_id: sc_tok}
    settled_ok = True
    for trade in ex1["trades"]:
        tid = trade["tradeId"]
        s_tr, _, _ = call("PATCH", f"/api/matching/trades/{tid}/status", {"tradeStatus": "TRANSFER"}, token=b1_tok)
        s_st, _, _ = call("POST", "/api/settlement", {"tradeId": tid}, token=seller_tokens[trade["sellerId"]])
        if s_tr != 200 or s_st not in (200, 201):
            settled_ok = False
    check("All 3 multi-seller trades transition MATCHED -> TRANSFER -> SETTLEMENT", settled_ok)

    # Poll until outbox marks all 3 trades SETTLED
    all_settled = False
    for _ in range(20):
        statuses = []
        for trade in ex1["trades"]:
            _, t_now, _ = call("GET", f"/api/matching/trades/{trade['tradeId']}", token=b1_tok)
            statuses.append(t_now.get("tradeStatus") if isinstance(t_now, dict) else None)
        if all(st == "SETTLED" for st in statuses):
            all_settled = True
            break
        time.sleep(0.5)
    check("Transactional outbox delivers SETTLED status to all 3 trades", all_settled)

    _, wb1, _ = call("GET", "/api/wallet/balance", token=b1_tok)
    _, wsa, _ = call("GET", "/api/wallet/balance", token=sa_tok)
    _, wsb, _ = call("GET", "/api/wallet/balance", token=sb_tok)
    _, wsc, _ = call("GET", "/api/wallet/balance", token=sc_tok)
    buyer_spent = Decimal("50.00") - Decimal(str(wb1["balance"]))
    sellers_earned = Decimal(str(wsa["balance"])) + Decimal(str(wsb["balance"])) + Decimal(str(wsc["balance"]))
    check(
        "Wallet conservation: buyer debit == sum of 3 seller credits (₹0.97)",
        buyer_spent == sellers_earned == Decimal("0.97"),
        f"buyer_spent={buyer_spent}, sellers_earned={sellers_earned}",
    )

    # 6. Transactional Atomicity Test (Listing A valid + Listing B stale price -> 409 & Listing A untouched!)
    _, la_atom, _ = call("POST", "/api/matching/list", {"sellerId": sa_id, "energyAmount": 10.0, "pricePerUnit": 0.03}, token=sa_tok)
    _, lb_atom, _ = call("POST", "/api/matching/list", {"sellerId": sb_id, "energyAmount": 10.0, "pricePerUnit": 0.03}, token=sb_tok)
    # Seller B raises price after quote
    call("PUT", f"/api/matching/listings/{lb_atom['listingId']}", {"pricePerUnit": 0.09}, token=sb_tok)

    s_atom, b_atom, _ = call("POST", "/api/matching/recommendations/execute", {
        "buyerId": b2_id,
        "items": [
            {"listingId": la_atom["listingId"], "energyAmount": 4.0, "expectedPricePerUnit": 0.03},
            {"listingId": lb_atom["listingId"], "energyAmount": 4.0, "expectedPricePerUnit": 0.03},  # stale!
        ],
    }, token=b2_tok)
    _, la_after, _ = call("GET", f"/api/matching/listings/{la_atom['listingId']}", token=b2_tok)
    _, b2_trades, _ = call("GET", "/api/matching/trades?mine=true", token=b2_tok)
    check(
        "Transactional atomicity: stale 2nd listing returns 409 and rolls back 1st listing completely",
        s_atom == 409
        and Decimal(str(la_after["availableAmount"])) == Decimal("10.000")
        and len(b2_trades) == 0,
        f"http={s_atom}, la_remaining={la_after.get('availableAmount')}, b2_trades={len(b2_trades)}",
    )

    # 7. Concurrent multi-seller execution in OPPOSITE listing order (deadlock & overselling check)
    payload_order_ab = {
        "buyerId": b1_id,
        "items": [
            {"listingId": la_atom["listingId"], "energyAmount": 8.0, "expectedPricePerUnit": 0.03},
            {"listingId": lb_atom["listingId"], "energyAmount": 8.0, "expectedPricePerUnit": 0.09},
        ],
    }
    payload_order_ba = {
        "buyerId": b2_id,
        "items": [
            {"listingId": lb_atom["listingId"], "energyAmount": 8.0, "expectedPricePerUnit": 0.09},
            {"listingId": la_atom["listingId"], "energyAmount": 8.0, "expectedPricePerUnit": 0.03},
        ],
    }
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
        f1 = pool.submit(call, "POST", "/api/matching/recommendations/execute", payload_order_ab, b1_tok)
        f2 = pool.submit(call, "POST", "/api/matching/recommendations/execute", payload_order_ba, b2_tok)
        r1_s, _, _ = f1.result()
        r2_s, _, _ = f2.result()

    _, la_conc, _ = call("GET", f"/api/matching/listings/{la_atom['listingId']}", token=b1_tok)
    _, lb_conc, _ = call("GET", f"/api/matching/listings/{lb_atom['listingId']}", token=b1_tok)
    check(
        "Concurrent opposite-order multi-seller execute: 1 wins (200), 1 rejected (409), 0 deadlocks, 0 overselling",
        sorted([r1_s, r2_s]) == [200, 409]
        and Decimal(str(la_conc["availableAmount"])) == Decimal("2.000")
        and Decimal(str(lb_conc["availableAmount"])) == Decimal("2.000"),
        f"statuses={[r1_s, r2_s]}, remaining=({la_conc.get('availableAmount')}, {lb_conc.get('availableAmount')})",
    )

    # Cancel remaining test listings so DB stays tidy
    call("DELETE", f"/api/matching/listings/{l3['listingId']}", token=sc_tok)
    call("DELETE", f"/api/matching/listings/{la_atom['listingId']}", token=sa_tok)
    call("DELETE", f"/api/matching/listings/{lb_atom['listingId']}", token=sb_tok)

    # 8. Rate limiting behind Nginx with spoofed X-Forwarded-For headers
    got_429 = False
    retry_after = None
    for i in range(35):
        st, _, hdrs = call(
            "POST",
            "/api/auth/login",
            {"email": "ratelimit-test@example.com", "password": "wrong"},
            headers={"X-Forwarded-For": f"198.51.100.{i + 1}"},
        )
        if st == 429:
            got_429 = True
            retry_after = hdrs.get("Retry-After") or hdrs.get("retry-after")
            break
    check(
        "Rate limiting behind Nginx ignores spoofed X-Forwarded-For and enforces 429 + Retry-After",
        got_429 and retry_after is not None,
        f"got_429={got_429}, Retry-After={retry_after}",
    )

    passed = sum(1 for r in results if r)
    print(f"\nSummary: {passed}/{len(results)} Phase 3 live checks PASSED.")
    sys.exit(0 if passed == len(results) else 1)


if __name__ == "__main__":
    main()
