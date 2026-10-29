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

function normalizeError(error) {
  if (error?.response?.data) {
    const body = error.response.data;
    return { status: body.status, code: body.error, message: body.message };
  }
  if (error?.response) {
    return {
      status: error.response.status,
      code: "UNKNOWN_ERROR",
      message: error.message || "Request failed",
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
});

