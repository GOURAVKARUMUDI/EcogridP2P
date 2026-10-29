package com.ecogrid.prosumer.entity;

/**
 * Platform roles. Each maps to a genuinely different frontend experience
 * (see docs/role-based-access.md) and is enforced server-side, not just by
 * hiding UI:
 *
 *  - ADMIN: full platform control (user management, service health, audit).
 *  - PROSUMER: owns a grid-connected generation asset — sells surplus energy
 *              and may also buy (a prosumer is producer + consumer).
 *  - BUYER: pure consumer — purchases energy on the marketplace only.
 *  - OPERATOR: grid/control-room monitoring — cross-account visibility into
 *              telemetry, trades and settlements, but not user management.
 *
 * Only PROSUMER and BUYER are self-registerable via {@code POST /api/auth/register}
 * (see AuthService) — ADMIN and OPERATOR accounts are provisioned by an
 * existing ADMIN via {@code POST /api/prosumers}.
 */
public enum Role {
    ADMIN,
    PROSUMER,
    BUYER,
    OPERATOR
}
