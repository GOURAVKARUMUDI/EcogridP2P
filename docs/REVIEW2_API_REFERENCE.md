# EcoGrid P2P — API Reference Specification

**Base Gateway URL:** `http://localhost:8080`  
**Security Model:** Bearer JWT in `Authorization` header, Gateway-injected `X-Auth-*` downstream headers, `X-Internal-Token` service-to-service validation.

---

## 1. Gateway Security & Header Contracts

### Inbound to API Gateway:
- Public endpoints require no authentication.
- Protected endpoints require: `Authorization: Bearer <jwt-token>`.
- Client-supplied `X-Auth-*` and `X-Internal-Token` headers are **strictly stripped** by `JwtAuthenticationFilter` before routing to internal services.

### Downstream Forwarded Headers (Mints by Gateway):
| Header Name | Type | Description |
|---|---|---|
| `X-Auth-Role` | String | User role extracted from JWT claim (`PROSUMER`, `BUYER`, `OPERATOR`, `ADMIN`) |
| `X-Auth-Prosumer-Id` | UUID | Prosumer UUID extracted from JWT claim `prosumerId` |
| `X-Auth-Subject` | String | User email address extracted from JWT subject claim |

### Internal Service-to-Service Header:
| Header Name | Description |
|---|---|
| `X-Internal-Token` | Shared secret header for authorized inter-service operations (e.g. Settlement Service -> Matching Service) |

---

## 2. Authentication & Prosumer Service (`/api/auth/**`, `/api/prosumers/**`)

### 2.1 Register New Account
- **Method:** `POST`
- **Route:** `/api/auth/register` *(or `/api/prosumers/auth/register`)*
- **Access:** Public (Restricted to `PROSUMER` and `BUYER` roles; self-registration as `ADMIN` or `OPERATOR` returns HTTP 400).
- **Request Body:**
```json
{
  "name": "Jane Doe",
  "email": "jane@example.com",
  "password": "SecurePassword123!",
  "role": "PROSUMER",
  "meterId": "MTR-98210",
  "location": "Sector 4B Microgrid"
}
```
- **Response (201 Created):**
```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "prosumerId": "a7395804-942b-4228-98e3-fcf1b8bbf40e",
  "name": "Jane Doe",
  "email": "jane@example.com",
  "role": "PROSUMER"
}
```

### 2.2 User Login
- **Method:** `POST`
- **Route:** `/api/auth/login` *(or `/api/prosumers/auth/login`)*
- **Access:** Public
- **Request Body:**
```json
{
  "email": "jane@example.com",
  "password": "SecurePassword123!"
}
```
- **Response (200 OK):**
```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "prosumerId": "a7395804-942b-4228-98e3-fcf1b8bbf40e",
  "name": "Jane Doe",
  "email": "jane@example.com",
  "role": "PROSUMER"
}
```

### 2.3 Get Current Prosumer Profile
- **Method:** `GET`
- **Route:** `/api/prosumers/{id}`
- **Access:** Authenticated (Owner or `ADMIN`/`OPERATOR`)
- **Response (200 OK):**
```json
{
  "id": "a7395804-942b-4228-98e3-fcf1b8bbf40e",
  "name": "Jane Doe",
  "email": "jane@example.com",
  "role": "PROSUMER",
  "status": "ACTIVE",
  "meterId": "MTR-98210",
  "location": "Sector 4B Microgrid",
  "createdAt": "2026-10-29T10:00:00Z"
}
```

### 2.4 Administrative Audit Trail
- **Method:** `GET`
- **Route:** `/api/prosumers/admin/audit-logs`
- **Access:** `ADMIN` only
- **Response (200 OK):** Page of audit logs (`id`, `actorId`, `eventType`, `details`, `createdAt`).

---

## 3. Telemetry Service (`/api/telemetry/**`)

### 3.1 Submit Smart Meter Reading
- **Method:** `POST`
- **Route:** `/api/telemetry`
- **Access:** Authenticated (`PROSUMER` own ID, or `ADMIN`/`OPERATOR`)
- **Request Body:**
```json
{
  "prosumerId": "a7395804-942b-4228-98e3-fcf1b8bbf40e",
  "energyProducedKwh": 45.2,
  "energyConsumedKwh": 15.0,
  "voltage": 230.1,
  "frequency": 50.01,
  "timestamp": "2026-10-29T12:00:00Z"
}
```
- **Response (201 Created):**
```json
{
  "telemetryId": "b1827402-9a01-4472-8812-32a893c52e80",
  "prosumerId": "a7395804-942b-4228-98e3-fcf1b8bbf40e",
  "energyProducedKwh": 45.2,
  "energyConsumedKwh": 15.0,
  "netSurplusKwh": 30.2,
  "voltage": 230.1,
  "frequency": 50.01,
  "timestamp": "2026-10-29T12:00:00Z"
}
```

### 3.2 Get Latest Reading for Prosumer
- **Method:** `GET`
- **Route:** `/api/telemetry/{prosumerId}/latest`
- **Access:** Authenticated (Owner, `ADMIN`, or `OPERATOR`)
- **Response (200 OK):** Latest `TelemetryDTO` or HTTP 404.

---

## 4. Matching Service (`/api/matching/**`)

### 4.1 Publish Energy Sell Listing
- **Method:** `POST`
- **Route:** `/api/matching/list`
- **Access:** Authenticated (`PROSUMER` own `sellerId`, or `ADMIN`)
- **Request Body:**
```json
{
  "sellerId": "a7395804-942b-4228-98e3-fcf1b8bbf40e",
  "energyAmountKwh": 30.0,
  "pricePerKwh": 0.12,
  "durationHours": 4
}
```
- **Response (201 Created):**
```json
{
  "id": "c9284011-8271-4601-9a11-540192837401",
  "sellerId": "a7395804-942b-4228-98e3-fcf1b8bbf40e",
  "energyAmountKwh": 30.0,
  "pricePerKwh": 0.12,
  "status": "ACTIVE",
  "createdAt": "2026-10-29T12:10:00Z",
  "expiresAt": "2026-10-29T16:10:00Z"
}
```

### 4.2 Browse Active Listings
- **Method:** `GET`
- **Route:** `/api/matching/listings`
- **Access:** Public or Authenticated (Returned sorted by `pricePerKwh ASC`)
- **Response (200 OK):**
```json
[
  {
    "id": "c9284011-8271-4601-9a11-540192837401",
    "sellerId": "a7395804-942b-4228-98e3-fcf1b8bbf40e",
    "energyAmountKwh": 30.0,
    "pricePerKwh": 0.12,
    "status": "ACTIVE"
  }
]
```

### 4.3 Execute Order Match
- **Method:** `POST`
- **Route:** `/api/matching/match`
- **Access:** Authenticated (`BUYER` or `PROSUMER` own `buyerId`, or `ADMIN`)
- **Request Body:**
```json
{
  "buyerId": "e8110a34-1111-2222-3333-444455556666",
  "listingId": "c9284011-8271-4601-9a11-540192837401",
  "energyAmountKwh": 20.0,
  "maxPricePerKwh": 0.15
}
```
- **Response (200 OK):**
```json
{
  "tradeId": "d0192834-4482-4112-9812-748291029384",
  "buyerId": "e8110a34-1111-2222-3333-444455556666",
  "sellerId": "a7395804-942b-4228-98e3-fcf1b8bbf40e",
  "energyAmountKwh": 20.0,
  "pricePerKwh": 0.12,
  "totalAmount": 2.40,
  "status": "MATCHED",
  "createdAt": "2026-10-29T12:15:00Z"
}
```

### 4.4 Get Trade by ID
- **Method:** `GET`
- **Route:** `/api/matching/trades/{id}`
- **Access:** Authenticated (Buyer, Seller, `ADMIN`, `OPERATOR`)
- **Response (200 OK):** `TradeResponse`

### 4.5 Update Trade Status
- **Method:** `PATCH`
- **Route:** `/api/matching/trades/{id}/status`
- **Access:** Parties to the trade, `ADMIN`, `OPERATOR`, or Internal Service with `X-Internal-Token`
- **`SETTLED` restriction:** only the Settlement service (`X-Internal-Token`) may set `SETTLED`. All other callers, including `ADMIN` and `OPERATOR`, get HTTP 403.
- **Enforced Lifecycle:** `MATCHED` -> `TRANSFER` -> `SETTLED` or `CANCELLED`. Terminal states (`SETTLED`, `CANCELLED`) cannot be changed.

---

## 5. Settlement Service (`/api/settlement/**`)

### 5.1 Execute Settlement
- **Method:** `POST`
- **Route:** `/api/settlement`
- **Access:** Authenticated (Buyer, Seller, `ADMIN`, `OPERATOR`)
- **Request Body:**
```json
{
  "tradeId": "d0192834-4482-4112-9812-748291029384"
}
```
- **Amount:** the server calculates `transferAmount` = energy × clearing price, rounded half-up to 2 decimals. `transferAmount` may be sent, but a different value returns HTTP 400. Cancelled trades return HTTP 409.
- **Response (201 Created):**
```json
{
  "settlementId": "f0192847-1928-4491-9128-482910293847",
  "tradeId": "d0192834-4482-4112-9812-748291029384",
  "buyerId": "e8110a34-1111-2222-3333-444455556666",
  "sellerId": "a7395804-942b-4228-98e3-fcf1b8bbf40e",
  "energyAmountKwh": 20.0,
  "pricePerKwh": 0.12,
  "totalAmount": 2.40,
  "status": "SETTLED",
  "transactionHash": "a6d3bf8e414ca2b0124707df194b6d5102f8319e34dc387431f41508db289947",
  "completedAt": "2026-10-29T12:20:00Z"
}
```
- **Duplicate Prevention:** If trade is already settled, returns HTTP 409 Conflict:
```json
{
  "error": "CONFLICT",
  "message": "Trade has already been settled"
}
```

### 5.2 Verify Cryptographic Hash Integrity
- **Method:** `GET`
- **Route:** `/api/settlement/{id}/verify`
- **Access:** Authenticated
- **Response (200 OK):**
```json
{
  "settlementId": "f0192847-1928-4491-9128-482910293847",
  "valid": true,
  "computedHash": "a6d3bf8e414ca2b0124707df194b6d5102f8319e34dc387431f41508db289947",
  "storedHash": "a6d3bf8e414ca2b0124707df194b6d5102f8319e34dc387431f41508db289947"
}
```

