import axios, { AxiosError } from "axios";
import type { ApiErrorBody } from "@/types";

// SINGLE point of contact with the backend: every request goes through the
// API Gateway (never directly to a microservice), matching the platform's
// security architecture — see docs/security.md and docs/architecture.md.
const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || "http://localhost:8080";

export const api = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    "Content-Type": "application/json",
  },
});

const TOKEN_KEY = "ecogrid.auth.token";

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
    if (body) {
      return { status: body.status, code: body.error, message: body.message };
    }
    if (axiosError.response) {
      return {
        status: axiosError.response.status,
        code: "UNKNOWN_ERROR",
        message: axiosError.message,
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
      setStoredToken(null);
      if (!window.location.pathname.startsWith("/login")) {
        window.location.href = "/login";
      }
    }
    return Promise.reject(error);
  }
);
