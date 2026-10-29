import type { Role } from "@/types";

/** Where a login (or a bare /admin, /prosumer, /buyer, /operator hit) sends each role. */
const ROLE_HOME: Record<Role, string> = {
  ADMIN: "/admin/overview",
  PROSUMER: "/prosumer/dashboard",
  BUYER: "/buyer/marketplace",
  OPERATOR: "/operator/operations",
};

export function roleHomePath(role: Role): string {
  return ROLE_HOME[role];
}

/** The route prefix each role's UI lives under — used to guard cross-role navigation. */
const ROLE_PREFIX: Record<Role, string> = {
  ADMIN: "/admin",
  PROSUMER: "/prosumer",
  BUYER: "/buyer",
  OPERATOR: "/operator",
};

export function roleBasePath(role: Role): string {
  return ROLE_PREFIX[role];
}
