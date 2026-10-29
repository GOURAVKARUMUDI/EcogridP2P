import type { ReactNode } from "react";
import { Navigate } from "react-router-dom";
import { useAuth } from "@/context/AuthContext";
import type { Role } from "@/types";

/**
 * Frontend routing gate: unauthenticated visitors go to /login, and a user
 * whose role isn't in `allowedRoles` goes to /403 — this is a UX nicety, not
 * the real security boundary. Manually typing another role's URL is also
 * rejected independently by the backend (every service re-checks the caller's
 * role from the Gateway-forwarded headers on every request; see
 * docs/role-based-access.md), so hiding this component's guard would still
 * not grant access to another role's data.
 */
export function ProtectedRoute({ children, allowedRoles }: { children: ReactNode; allowedRoles?: Role[] }) {
  const { isAuthenticated, prosumer } = useAuth();

  if (!isAuthenticated || !prosumer) {
    return <Navigate to="/login" replace />;
  }

  if (allowedRoles && !allowedRoles.includes(prosumer.role)) {
    return <Navigate to="/403" replace />;
  }

  return <>{children}</>;
}
