/* eslint-disable react-refresh/only-export-components */
import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import type { Prosumer, LoginPayload, RegisterPayload } from "@/types";
import { authService } from "@/services/auth";
import {
  clearStoredSession,
  getStoredToken,
  isTokenExpired,
  normalizeError,
  PROSUMER_STORAGE_KEY,
  setStoredToken,
} from "@/services/api";

const PROSUMER_KEY = PROSUMER_STORAGE_KEY;

interface AuthContextValue {
  prosumer: Prosumer | null;
  token: string | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  /** Resolves with the freshly-logged-in prosumer (including role) so callers can redirect immediately. */
  login: (payload: LoginPayload) => Promise<Prosumer>;
  register: (payload: RegisterPayload) => Promise<Prosumer>;
  updateProsumer: (updated: Prosumer) => void;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [token, setToken] = useState<string | null>(() => {
    const stored = getStoredToken();
    if (!stored || isTokenExpired(stored)) {
      clearStoredSession();
      return null;
    }
    return stored;
  });
  const [prosumer, setProsumer] = useState<Prosumer | null>(() => {
    const stored = getStoredToken();
    if (!stored || isTokenExpired(stored)) {
      return null;
    }
    const raw = localStorage.getItem(PROSUMER_KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw) as Prosumer;
    } catch {
      clearStoredSession();
      return null;
    }
  });
  const [isLoading, setIsLoading] = useState(false);

  useEffect(() => {
    if (prosumer) {
      localStorage.setItem(PROSUMER_KEY, JSON.stringify(prosumer));
    } else {
      localStorage.removeItem(PROSUMER_KEY);
    }
  }, [prosumer]);

  async function login(payload: LoginPayload): Promise<Prosumer> {
    setIsLoading(true);
    try {
      const response = await authService.login(payload);
      setStoredToken(response.token);
      setToken(response.token);
      setProsumer(response.prosumer);
      return response.prosumer;
    } catch (error) {
      throw normalizeError(error);
    } finally {
      setIsLoading(false);
    }
  }

  async function register(payload: RegisterPayload) {
    setIsLoading(true);
    try {
      return await authService.register(payload);
    } catch (error) {
      throw normalizeError(error);
    } finally {
      setIsLoading(false);
    }
  }

  function updateProsumer(updated: Prosumer) {
    setProsumer(updated);
  }

  function logout() {
    clearStoredSession();
    setToken(null);
    setProsumer(null);
  }

  const value = useMemo<AuthContextValue>(
    () => ({
      prosumer,
      token,
      isAuthenticated: Boolean(token && prosumer),
      isLoading,
      login,
      register,
      updateProsumer,
      logout,
    }),
    [prosumer, token, isLoading]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used within an AuthProvider");
  return ctx;
}
