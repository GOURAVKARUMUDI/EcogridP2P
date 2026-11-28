import axios, { AxiosError } from "axios";
import type { ApiErrorBody } from "@/types";

// SINGLE point of contact with the backend: every request goes through the
// API Gateway (never directly to a microservice), matching the platform's
// security architecture — see docs/security.md and docs/architecture.md.
const RAW_API_BASE_URL = import.meta.env.VITE_API_BASE_URL;
// Undefined (local dev without .env) defaults to localhost:8080; empty string "" enables same-origin /api/** behind Nginx.
const API_BASE_URL = RAW_API_BASE_URL === undefined ? "http://localhost:8080" : RAW_API_BASE_URL;

export const api = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    "Content-Type": "application/json",
  },
});

const TOKEN_KEY = "ecogrid.auth.token";
export const PROSUMER_STORAGE_KEY = "ecogrid.auth.prosumer";

export function getStoredToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}

export function setStoredToken(token: string | null) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token);
  } else {
    localStorage.removeItem(TOKEN_KEY);
  }
}

export function clearStoredSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(PROSUMER_STORAGE_KEY);
}

/**
 * Client-side UX expiry check (backend ALWAYS re-verifies signature and exp).
 * Returns true if the token has an exp claim in the past.
 */
export function isTokenExpired(token: string | null): boolean {
  if (!token) return true;
  const parts = token.split(".");
  if (parts.length !== 3) return true;
  try {
    const base64 = parts[1].replace(/-/g, "+").replace(/_/g, "/");
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), "=");
    const payload = JSON.parse(atob(padded)) as { exp?: number };
    if (typeof payload.exp !== "number") return false;
    return payload.exp * 1000 <= Date.now();
  } catch {
    return true;
  }
}

api.interceptors.request.use((config) => {
  const token = getStoredToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

export interface NormalizedApiError {
  status: number;
  code: string;
  message: string;
}

/** Every service call funnels its error through this so the UI has one predictable shape. */
export function normalizeError(error: unknown): NormalizedApiError {
  if (axios.isAxiosError(error)) {
    const axiosError = error as AxiosError<ApiErrorBody>;
    const body = axiosError.response?.data;
    if (body && typeof body === "object" && typeof body.message === "string") {
      return {
        status: typeof body.status === "number" ? body.status : (axiosError.response?.status ?? 0),
        code: typeof body.error === "string" ? body.error : "API_ERROR",
        message: body.message,
      };
    }
    if (axiosError.response) {
      return {
        status: axiosError.response.status,
        code: axiosError.response.status === 503 ? "SERVICE_UNAVAILABLE" : "UNKNOWN_ERROR",
        message:
          axiosError.response.status === 503
            ? "A backend microservice is temporarily unavailable. Please try again shortly."
            : axiosError.message,
      };
    }
    return { status: 0, code: "NETWORK_ERROR", message: "Could not reach the API Gateway. Is the backend running?" };
  }
  return { status: 0, code: "UNKNOWN_ERROR", message: "An unexpected error occurred" };
}

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      clearStoredSession();
      if (!window.location.pathname.startsWith("/login")) {
        window.location.href = "/login";
      }
    }
    return Promise.reject(error);
  }
);
