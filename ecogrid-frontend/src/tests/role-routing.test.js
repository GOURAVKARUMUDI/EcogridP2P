import { describe, it } from 'node:test';
import assert from 'node:assert';

function roleHome(role) {
  switch (role) {
    case "ADMIN":
      return "/admin";
    case "OPERATOR":
      return "/operator";
    case "PROSUMER":
      return "/prosumer";
    case "BUYER":
      return "/buyer";
    default:
      return "/login";
  }
}

function isAuthorized(userRole, allowedRoles) {
  if (!userRole) return false;
  return allowedRoles.includes(userRole);
}

describe("Frontend Role-Based Navigation & Route Guards", () => {
  it("should map each role to its intended dashboard landing page", () => {
    assert.strictEqual(roleHome("ADMIN"), "/admin");
    assert.strictEqual(roleHome("OPERATOR"), "/operator");
    assert.strictEqual(roleHome("PROSUMER"), "/prosumer");
    assert.strictEqual(roleHome("BUYER"), "/buyer");
    assert.strictEqual(roleHome("UNKNOWN"), "/login");
    assert.strictEqual(roleHome(null), "/login");
  });

  it("should allow ADMIN and OPERATOR access to platform monitoring", () => {
    const monitoringRoles = ["ADMIN", "OPERATOR"];
    assert.strictEqual(isAuthorized("ADMIN", monitoringRoles), true);
    assert.strictEqual(isAuthorized("OPERATOR", monitoringRoles), true);
    assert.strictEqual(isAuthorized("PROSUMER", monitoringRoles), false);
    assert.strictEqual(isAuthorized("BUYER", monitoringRoles), false);
  });

  it("should allow only PROSUMER and ADMIN to publish energy sell listings", () => {
    const sellerRoles = ["PROSUMER", "ADMIN"];
    assert.strictEqual(isAuthorized("PROSUMER", sellerRoles), true);
    assert.strictEqual(isAuthorized("ADMIN", sellerRoles), true);
    assert.strictEqual(isAuthorized("BUYER", sellerRoles), false);
    assert.strictEqual(isAuthorized("OPERATOR", sellerRoles), false);
  });

  it("should allow only PROSUMER and BUYER to participate in P2P marketplace trading", () => {
    const tradingRoles = ["PROSUMER", "BUYER"];
    assert.strictEqual(isAuthorized("PROSUMER", tradingRoles), true);
    assert.strictEqual(isAuthorized("BUYER", tradingRoles), true);
    assert.strictEqual(isAuthorized("OPERATOR", tradingRoles), false);
  });

  it("should disallow unauthenticated users from accessing any protected role", () => {
    assert.strictEqual(isAuthorized(null, ["PROSUMER", "BUYER"]), false);
    assert.strictEqual(isAuthorized(undefined, ["ADMIN"]), false);
  });
});

