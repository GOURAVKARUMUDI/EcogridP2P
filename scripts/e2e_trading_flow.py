#!/usr/bin/env python3
"""
EcoGrid end-to-end check against a RUNNING stack (Eureka, Gateway, 4 services).

Everything goes through the API Gateway (default http://localhost:8080), except
the explicit "call a service directly" security checks. It creates two fresh
accounts (unique e-mails per run), so it can be re-run; it does write demo data
(users, a listing, trades, a settlement, wallet entries) to the database.

Usage:
    python3 scripts/e2e_trading_flow.py
    GATEWAY=http://localhost:8080 MATCHING_DIRECT=http://localhost:8083 python3 scripts/e2e_trading_flow.py

Exit code 0 only if every check passes. Only the Python standard library is used.
"""
import json
import os
import sys
import time
import uuid
import urllib.error
import urllib.request
from decimal import Decimal

GATEWAY = os.environ.get("GATEWAY", "http://localhost:8080")
MATCHING_DIRECT = os.environ.get("MATCHING_DIRECT", "http://localhost:8083")
SETTLEMENT_DIRECT = os.environ.get("SETTLEMENT_DIRECT", "http://localhost:8084")
PASSWORD = "E2e-Passw0rd!"  # test-only password for the throwaway accounts this script creates

results = []


def call(method, url, body=None, token=None, headers=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    for k, v in (headers or {}).items():
        req.add_header(k, v)
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            raw = resp.read().decode()
            return resp.status, (json.loads(raw) if raw else None)
    except urllib.error.HTTPError as e:
        raw = e.read().decode()
        try:
            return e.code, json.loads(raw) if raw else None
        except ValueError:
            return e.code, raw


def check(step, expected_status, status, body, extra_ok=True, note=""):
    ok = status == expected_status and extra_ok
    results.append(ok)
    mark = "PASS" if ok else "FAIL"
    detail = ""
    if isinstance(body, dict) and "error" in body:
        detail = f" error={body['error']}"
    print(f"[{mark}] {step}: HTTP {status} (expected {expected_status}){detail}{(' - ' + note) if note else ''}")
    if not ok:
        print("       body:", json.dumps(body)[:400] if not isinstance(body, str) else body[:400])
    return ok


def register_and_login(label, account_type):
    email = f"e2e-{label}-{uuid.uuid4().hex[:8]}@example.com"
    s, b = call("POST", f"{GATEWAY}/api/auth/register", {
        "name": f"E2E {label}", "email": email, "password": PASSWORD,
        "gridNodeId": "NODE-E2E-001", "accountType": account_type})
    check(f"Register {label} ({account_type})", 201, s, b)
    s, b = call("POST", f"{GATEWAY}/api/auth/login", {"email": email, "password": PASSWORD})
    check(f"Login {label} -> JWT", 200, s, b, isinstance(b, dict) and bool(b.get("token")))
    return b["token"], b["prosumer"]["prosumerId"]


def main():
    print(f"EcoGrid E2E against {GATEWAY}  ({time.strftime('%Y-%m-%d %H:%M:%S')})\n")

    # --- Accounts & authentication ------------------------------------------------
    seller_token, seller_id = register_and_login("seller", "PROSUMER")
    buyer_token, buyer_id = register_and_login("buyer", "BUYER")

    s, b = call("POST", f"{GATEWAY}/api/auth/register", {
        "name": "Sneaky", "email": f"e2e-admin-{uuid.uuid4().hex[:8]}@example.com", "password": PASSWORD,
        "gridNodeId": "NODE-E2E-001", "accountType": "ADMIN"})
    check("Self-register as ADMIN is refused", 400, s, b)

    s, b = call("POST", f"{GATEWAY}/api/auth/login", {"email": "nobody@example.com", "password": "wrong-password"})
    check("Login with bad credentials", 401, s, b)

    s, b = call("GET", f"{GATEWAY}/api/matching/listings")
    check("No JWT at the Gateway", 401, s, b)

    s, b = call("GET", f"{GATEWAY}/api/matching/listings", token=seller_token[:-4] + "abcd")
    check("Tampered JWT at the Gateway", 401, s, b)

    # --- Direct calls that bypass the Gateway ---------------------------------------
    if os.environ.get("SKIP_DIRECT_CHECKS", "false").lower() != "true":
        s, b = call("GET", f"{MATCHING_DIRECT}/api/matching/trades", headers={"X-Auth-Role": "ADMIN"})
        check("Direct to Matching with forged X-Auth-Role: ADMIN, no JWT", 401, s, b)

        s, b = call("POST", f"{SETTLEMENT_DIRECT}/api/wallet/deposit", {"amount": 1000},
                    headers={"X-Auth-Role": "BUYER", "X-Auth-Prosumer-Id": buyer_id})
        check("Direct to Settlement: forged headers try to add wallet funds", 401, s, b)

        s, b = call("GET", f"{MATCHING_DIRECT}/api/matching/trades", token=buyer_token, headers={"X-Auth-Role": "ADMIN"})
        check("Direct with BUYER JWT + forged ADMIN header (token role wins)", 403, s, b)

    # --- Telemetry --------------------------------------------------------------------
    s, b = call("POST", f"{GATEWAY}/api/telemetry",
                {"prosumerId": seller_id, "energyGenerated": 12.5, "energyConsumed": 2.5}, token=seller_token)
    check("Seller records a meter reading", 201, s, b)
    s, b = call("GET", f"{GATEWAY}/api/telemetry/{seller_id}", token=buyer_token)
    check("Buyer reads seller's telemetry", 403, s, b)

    # --- Listing ----------------------------------------------------------------------
    s, b = call("POST", f"{GATEWAY}/api/matching/list",
                {"sellerId": buyer_id, "energyAmount": 5, "pricePerUnit": 0.10}, token=buyer_token)
    check("BUYER tries to publish a listing", 403, s, b)

    s, b = call("POST", f"{GATEWAY}/api/matching/list",
                {"sellerId": seller_id, "energyAmount": 0, "pricePerUnit": 0.10}, token=seller_token)
    check("Listing with 0 kWh is rejected", 400, s, b)

    s, listing = call("POST", f"{GATEWAY}/api/matching/list",
                      {"sellerId": seller_id, "energyAmount": 100, "pricePerUnit": 0.10}, token=seller_token)
    check("Seller lists 100 kWh at 0.10/kWh", 201, s, listing)
    listing_id = listing["listingId"]

    s, b = call("PUT", f"{GATEWAY}/api/matching/listings/{listing_id}", {"pricePerUnit": 0.01}, token=buyer_token)
    check("Buyer tries to change the seller's price", 403, s, b)

    s, b = call("GET", f"{GATEWAY}/api/matching/listings?maxPrice=0.10", token=buyer_token)
    check("Marketplace search maxPrice=0.10 shows the listing", 200, s, b,
          isinstance(b, list) and any(l["listingId"] == listing_id for l in b))

    # --- Order (idempotent) -----------------------------------------------------------
    order = {"buyerId": buyer_id, "energyAmount": 40, "maxPrice": 0.10}
    key = str(uuid.uuid4())
    s, trade = call("POST", f"{GATEWAY}/api/matching/match", order, token=buyer_token, headers={"Idempotency-Key": key})
    check("Buyer orders 40 kWh (max 0.10)", 200, s, trade,
          isinstance(trade, dict) and trade.get("listingId") == listing_id)
    trade_id = trade["tradeId"]
    s, again = call("POST", f"{GATEWAY}/api/matching/match", order, token=buyer_token, headers={"Idempotency-Key": key})
    check("Same order resent with same Idempotency-Key returns the same trade", 200, s, again,
          isinstance(again, dict) and again.get("tradeId") == trade_id)

    s, l = call("GET", f"{GATEWAY}/api/matching/listings/{listing_id}", token=seller_token)
    check("Listing now has 60 kWh left (not 20)", 200, s, l,
          isinstance(l, dict) and Decimal(str(l["availableAmount"])) == Decimal("60"))

    s, b = call("POST", f"{GATEWAY}/api/matching/match",
                {"buyerId": seller_id, "energyAmount": 1, "maxPrice": 0.10}, token=seller_token)
    check("Seller cannot buy their own listing", 404, s, b)

    s, other = call("POST", f"{GATEWAY}/api/matching/match", {"buyerId": buyer_id, "energyAmount": 10, "maxPrice": 0.10},
                    token=buyer_token, headers={"Idempotency-Key": str(uuid.uuid4())})
    check("Second order of 10 kWh", 200, s, other)
    s, b = call("PATCH", f"{GATEWAY}/api/matching/trades/{other['tradeId']}/status", {"tradeStatus": "CANCELLED"},
                token=buyer_token)
    check("Buyer cancels the second order", 200, s, b)
    s, l = call("GET", f"{GATEWAY}/api/matching/listings/{listing_id}", token=seller_token)
    check("Cancelled kWh returned to the listing (back to 60)", 200, s, l,
          isinstance(l, dict) and Decimal(str(l["availableAmount"])) == Decimal("60"))

    # --- Trade lifecycle & settlement ---------------------------------------------------
    s, b = call("PATCH", f"{GATEWAY}/api/matching/trades/{trade_id}/status", {"tradeStatus": "SETTLED"}, token=buyer_token)
    check("Buyer tries to mark the trade SETTLED without paying", 403, s, b)

    s, b = call("PATCH", f"{GATEWAY}/api/matching/trades/{trade_id}/status", {"tradeStatus": "TRANSFER"}, token=seller_token)
    check("Seller marks the (simulated) energy transfer", 200, s, b)

    s, b = call("POST", f"{GATEWAY}/api/settlement", {"tradeId": trade_id}, token=buyer_token)
    check("Settle with an empty wallet", 409, s, b, isinstance(b, dict) and b.get("error") == "INSUFFICIENT_BALANCE")

    s, b = call("POST", f"{GATEWAY}/api/wallet/deposit", {"amount": 10}, token=buyer_token)
    check("Buyer adds 10.00 simulated funds", 200, s, b)

    s, b = call("POST", f"{GATEWAY}/api/settlement", {"tradeId": trade_id, "transferAmount": 0.01}, token=buyer_token)
    check("Settle with a lowballed transferAmount", 400, s, b)

    s, settlement = call("POST", f"{GATEWAY}/api/settlement", {"tradeId": trade_id}, token=buyer_token)
    check("Settle: amount computed by server (40 x 0.10 = 4.00)", 201, s, settlement,
          isinstance(settlement, dict) and Decimal(str(settlement.get("transferAmount"))) == Decimal("4.00"))
    settlement_id = settlement["settlementId"]

    s, b = call("POST", f"{GATEWAY}/api/settlement", {"tradeId": trade_id}, token=buyer_token)
    check("Settling the same trade twice", 409, s, b)

    s, wb = call("GET", f"{GATEWAY}/api/wallet/balance", token=buyer_token)
    check("Buyer balance is 6.00", 200, s, wb, isinstance(wb, dict) and Decimal(str(wb["balance"])) == Decimal("6.00"))
    s, ws = call("GET", f"{GATEWAY}/api/wallet/balance", token=seller_token)
    check("Seller balance is 4.00", 200, s, ws, isinstance(ws, dict) and Decimal(str(ws["balance"])) == Decimal("4.00"))

    s, t = call("GET", f"{GATEWAY}/api/matching/trades/{trade_id}", token=seller_token)
    check("Trade is now SETTLED in Matching", 200, s, t, isinstance(t, dict) and t.get("tradeStatus") == "SETTLED")

    s, v = call("GET", f"{GATEWAY}/api/settlement/{settlement_id}/verify", token=seller_token)
    check("SHA-256 hash recomputes and matches", 200, s, v, isinstance(v, dict) and v.get("verified") is True)

    s, ledger = call("GET", f"{GATEWAY}/api/wallet/transactions", token=buyer_token)
    check("Buyer ledger has DEBIT and DEPOSIT", 200, s, ledger,
          isinstance(ledger, dict) and {"DEBIT", "DEPOSIT"} <= {x["type"] for x in ledger["content"]})

    # --- Privacy of other users' data ----------------------------------------------------
    outsider_token, _ = register_and_login("outsider", "BUYER")
    s, b = call("GET", f"{GATEWAY}/api/settlement/{settlement_id}", token=outsider_token)
    check("Outsider reads someone else's settlement", 403, s, b)
    s, b = call("GET", f"{GATEWAY}/api/matching/trades/{trade_id}", token=outsider_token)
    check("Outsider reads someone else's trade", 403, s, b)
    s, b = call("GET", f"{GATEWAY}/api/matching/trades", token=outsider_token)
    check("Non-admin reads the platform-wide trade list", 403, s, b)
    s, b = call("GET", f"{GATEWAY}/api/wallet/{buyer_id}", token=outsider_token)
    check("Outsider reads another user's wallet", 403, s, b)

    # --- Withdraw listing (soft delete) -------------------------------------------------
    s, b = call("DELETE", f"{GATEWAY}/api/matching/listings/{listing_id}", token=seller_token)
    check("Seller withdraws the rest of the listing", 204, s, b)
    s, l = call("GET", f"{GATEWAY}/api/matching/listings/{listing_id}", token=seller_token)
    check("Listing is CANCELLED but kept for history", 200, s, l, isinstance(l, dict) and l.get("status") == "CANCELLED")

    passed = sum(results)
    print(f"\n{passed}/{len(results)} checks passed")
    return 0 if passed == len(results) else 1


if __name__ == "__main__":
    sys.exit(main())
