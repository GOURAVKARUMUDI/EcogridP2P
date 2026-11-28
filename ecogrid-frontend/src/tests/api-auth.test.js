import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert';

// In-memory mock localStorage for isolated testing
class LocalStorageMock {
  constructor() {
    this.store = {};
  }
  getItem(key) {
    return this.store[key] || null;
  }
  setItem(key, value) {
    this.store[key] = String(value);
  }
  removeItem(key) {
    delete this.store[key];
  }
  clear() {
    this.store = {};
  }
}

globalThis.localStorage = new LocalStorageMock();

const TOKEN_KEY = "ecogrid.auth.token";
const PROSUMER_KEY = "ecogrid.auth.prosumer";

function getStoredToken() {
  return localStorage.getItem(TOKEN_KEY);
}

function setStoredToken(token) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token);
  } else {
    localStorage.removeItem(TOKEN_KEY);
  }
}

function clearStoredSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(PROSUMER_KEY);
}

function isTokenExpired(token) {
  if (!token) return true;
  const parts = token.split(".");
  if (parts.length !== 3) return true;
  try {
    const base64 = parts[1].replace(/-/g, "+").replace(/_/g, "/");
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), "=");
    const payload = JSON.parse(Buffer.from(padded, "base64").toString("utf-8"));
    if (typeof payload.exp !== "number") return false;
    return payload.exp * 1000 <= Date.now();
  } catch {
    return true;
  }
}

function normalizeError(error) {
  if (error?.response?.data && typeof error.response.data === "object" && typeof error.response.data.message === "string") {
    const body = error.response.data;
    return {
      status: typeof body.status === "number" ? body.status : error.response.status,
      code: typeof body.error === "string" ? body.error : "API_ERROR",
      message: body.message,
    };
  }
  if (error?.response) {
    return {
      status: error.response.status,
      code: error.response.status === 503 ? "SERVICE_UNAVAILABLE" : "UNKNOWN_ERROR",
      message:
        error.response.status === 503
          ? "A backend microservice is temporarily unavailable. Please try again shortly."
          : error.message || "Request failed",
    };
  }
  if (error?.isAxiosError || error?.message?.includes("Network")) {
    return { status: 0, code: "NETWORK_ERROR", message: "Could not reach the API Gateway. Is the backend running?" };
  }
  return { status: 0, code: "UNKNOWN_ERROR", message: "An unexpected error occurred" };
}

describe("Frontend API Client & Token Management", () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it("should store and retrieve JWT token correctly", () => {
    assert.strictEqual(getStoredToken(), null);
    const mockToken = "eyJhbGciOiJIUzI1NiJ9.sample.token";
    setStoredToken(mockToken);
    assert.strictEqual(getStoredToken(), mockToken);
  });

  it("should clear token upon logout or null assignment", () => {
    setStoredToken("sample-token");
    assert.strictEqual(getStoredToken(), "sample-token");
    setStoredToken(null);
    assert.strictEqual(getStoredToken(), null);
  });

  it("should normalize structured backend ErrorResponse", () => {
    const mockAxiosError = {
      response: {
        status: 401,
        data: {
          status: 401,
          error: "TOKEN_EXPIRED",
          message: "JWT has expired. Please log in again."
        }
      }
    };

    const normalized = normalizeError(mockAxiosError);
    assert.strictEqual(normalized.status, 401);
    assert.strictEqual(normalized.code, "TOKEN_EXPIRED");
    assert.strictEqual(normalized.message, "JWT has expired. Please log in again.");
  });

  it("should handle network disconnects with friendly gateway offline message", () => {
    const mockNetworkError = {
      isAxiosError: true,
      message: "Network Error"
    };

    const normalized = normalizeError(mockNetworkError);
    assert.strictEqual(normalized.status, 0);
    assert.strictEqual(normalized.code, "NETWORK_ERROR");
    assert.strictEqual(normalized.message, "Could not reach the API Gateway. Is the backend running?");
  });

  it("should clear both JWT token and cached prosumer profile on session expiry", () => {
    setStoredToken("sample-token");
    localStorage.setItem(PROSUMER_KEY, JSON.stringify({ email: "buyer@example.com" }));
    clearStoredSession();
    assert.strictEqual(getStoredToken(), null);
    assert.strictEqual(localStorage.getItem(PROSUMER_KEY), null);
  });

  it("should detect expired vs active JWT tokens from exp claim", () => {
    const mkJwt = (exp) => {
      const h = Buffer.from(JSON.stringify({ alg: "HS256" })).toString("base64url");
      const p = Buffer.from(JSON.stringify({ sub: "user@example.com", exp })).toString("base64url");
      return `${h}.${p}.sig`;
    };
    const past = Math.floor(Date.now() / 1000) - 60;
    const future = Math.floor(Date.now() / 1000) + 3600;
    assert.strictEqual(isTokenExpired(mkJwt(past)), true);
    assert.strictEqual(isTokenExpired(mkJwt(future)), false);
    assert.strictEqual(isTokenExpired("not-a-jwt"), true);
  });

  it("should map non-JSON 503 downstream outage to friendly SERVICE_UNAVAILABLE error", () => {
    const normalized = normalizeError({
      response: { status: 503, data: "<html>503 Service Temporarily Unavailable</html>" },
      message: "Request failed with status code 503",
    });
    assert.strictEqual(normalized.status, 503);
    assert.strictEqual(normalized.code, "SERVICE_UNAVAILABLE");
    assert.ok(normalized.message.includes("temporarily unavailable"));
  });
});

