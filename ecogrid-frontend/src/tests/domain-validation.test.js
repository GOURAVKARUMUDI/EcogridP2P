import { describe, it } from 'node:test';
import assert from 'node:assert';

function validateRegistration({ name, email, password, gridNodeId, accountType }) {
  const errors = {};
  if (!name || name.trim() === '') errors.name = "name is required";
  if (!email || !email.includes('@') || !email.includes('.')) errors.email = "valid email is required";
  if (!password || password.length < 8) errors.password = "password must be at least 8 characters";
  if (!gridNodeId || gridNodeId.trim() === '') errors.gridNodeId = "gridNodeId is required";
  if (!accountType || !['PROSUMER', 'BUYER'].includes(accountType)) {
    errors.accountType = "Self-registration is restricted to PROSUMER or BUYER";
  }
  return { isValid: Object.keys(errors).length === 0, errors };
}

function validateTelemetry({ prosumerId, energyGenerated, energyConsumed }) {
  const errors = {};
  if (!prosumerId) errors.prosumerId = "prosumerId is required";
  if (energyGenerated === undefined || energyGenerated === null || Number(energyGenerated) < 0) {
    errors.energyGenerated = "energyGenerated cannot be negative";
  }
  if (energyConsumed === undefined || energyConsumed === null || Number(energyConsumed) < 0) {
    errors.energyConsumed = "energyConsumed cannot be negative";
  }
  const netSurplus = Number(energyGenerated || 0) - Number(energyConsumed || 0);
  return { isValid: Object.keys(errors).length === 0, errors, netSurplus };
}

function calculateTrade({ demandAmount, maxPrice, listingAvailable, listingPrice }) {
  if (Number(listingPrice) > Number(maxPrice)) {
    throw new Error("No match: listing price exceeds buyer ceiling");
  }
  const matchedAmount = Math.min(Number(demandAmount), Number(listingAvailable));
  const clearingPrice = Number(listingPrice);
  const transferAmount = matchedAmount * clearingPrice;
  return { matchedAmount, clearingPrice, transferAmount };
}

describe("Frontend Domain & Input Validation", () => {
  it("should validate valid prosumer registration payload", () => {
    const res = validateRegistration({
      name: "Ramesh Kumar",
      email: "ramesh@ecogrid.dev",
      password: "Password@123",
      gridNodeId: "NODE-NLR-001",
      accountType: "PROSUMER"
    });
    assert.strictEqual(res.isValid, true);
    assert.deepStrictEqual(res.errors, {});
  });

  it("should reject privilege escalation attempt to register as ADMIN", () => {
    const res = validateRegistration({
      name: "Hacker",
      email: "hacker@evil.com",
      password: "Password@123",
      gridNodeId: "NODE-001",
      accountType: "ADMIN"
    });
    assert.strictEqual(res.isValid, false);
    assert.strictEqual(res.errors.accountType, "Self-registration is restricted to PROSUMER or BUYER");
  });

  it("should validate and compute telemetry net surplus accurately", () => {
    const res = validateTelemetry({
      prosumerId: "11111111-1111-1111-1111-111111111111",
      energyGenerated: "5.5",
      energyConsumed: "2.1"
    });
    assert.strictEqual(res.isValid, true);
    assert.strictEqual(res.netSurplus, 3.4);
  });

  it("should reject negative energy readings in telemetry", () => {
    const res = validateTelemetry({
      prosumerId: "11111111-1111-1111-1111-111111111111",
      energyGenerated: "-1.0",
      energyConsumed: "2.0"
    });
    assert.strictEqual(res.isValid, false);
    assert.strictEqual(res.errors.energyGenerated, "energyGenerated cannot be negative");
  });

  it("should compute partial fills and uniform clearing price in trade matching", () => {
    // 5 kWh requested at ceiling 7.00, seller has 10 kWh at 6.00
    const trade = calculateTrade({
      demandAmount: 5,
      maxPrice: 7.00,
      listingAvailable: 10,
      listingPrice: 6.00
    });
    assert.strictEqual(trade.matchedAmount, 5);
    assert.strictEqual(trade.clearingPrice, 6.00);
    assert.strictEqual(trade.transferAmount, 30.00);

    // 8 kWh requested at ceiling 7.00, seller only has 3 kWh available
    const partialTrade = calculateTrade({
      demandAmount: 8,
      maxPrice: 7.00,
      listingAvailable: 3,
      listingPrice: 6.00
    });
    assert.strictEqual(partialTrade.matchedAmount, 3);
    assert.strictEqual(partialTrade.clearingPrice, 6.00);
    assert.strictEqual(partialTrade.transferAmount, 18.00);
  });
});

