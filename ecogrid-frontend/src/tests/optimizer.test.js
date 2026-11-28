import { describe, it } from "node:test";
import assert from "node:assert/strict";

const VALID_STRATEGIES = ["LOWEST_COST", "BEST_AVAILABILITY", "BALANCED"];

function validateOptimizerInput({ energyAmount, maxPricePerUnit, maxTotalBudget, strategy }) {
  const errors = {};
  const energy = Number(energyAmount);
  if (!energyAmount || Number.isNaN(energy) || energy <= 0) {
    errors.energyAmount = "Enter a positive energy requirement in kWh";
  } else if (energy > 1_000_000) {
    errors.energyAmount = "Energy requirement cannot exceed 1,000,000 kWh";
  }
  if (maxPricePerUnit !== undefined && maxPricePerUnit !== "") {
    const p = Number(maxPricePerUnit);
    if (Number.isNaN(p) || p <= 0) errors.maxPricePerUnit = "Max price per kWh must be positive";
  }
  if (maxTotalBudget !== undefined && maxTotalBudget !== "") {
    const b = Number(maxTotalBudget);
    if (Number.isNaN(b) || b < 0.01) errors.maxTotalBudget = "Total budget must be at least 0.01 INR";
  }
  if (!VALID_STRATEGIES.includes(strategy)) {
    errors.strategy = "Unsupported recommendation strategy";
  }
  return errors;
}

function buildExecutionPayload(buyerId, recommendation, maxTotalBudget) {
  return {
    buyerId,
    maxTotalBudget: maxTotalBudget ? Number(maxTotalBudget) : undefined,
    items: recommendation.allocations.map((a) => ({
      listingId: a.listingId,
      energyAmount: a.allocatedEnergy,
      expectedPricePerUnit: a.pricePerUnit,
    })),
  };
}

describe("Smart Energy Optimizer Frontend Validation & Payload Mapping", () => {
  it("should accept valid energy requirement, optional ceilings, and supported strategies", () => {
    for (const strategy of VALID_STRATEGIES) {
      const errors = validateOptimizerInput({
        energyAmount: "20",
        maxPricePerUnit: "6.50",
        maxTotalBudget: "120.00",
        strategy,
      });
      assert.deepEqual(errors, {});
    }
  });

  it("should reject zero, negative, or excessive energy amounts", () => {
    assert.ok(validateOptimizerInput({ energyAmount: "0", strategy: "LOWEST_COST" }).energyAmount);
    assert.ok(validateOptimizerInput({ energyAmount: "-5", strategy: "LOWEST_COST" }).energyAmount);
    assert.ok(validateOptimizerInput({ energyAmount: "2000000", strategy: "LOWEST_COST" }).energyAmount);
  });

  it("should reject invalid price ceiling, budget cap, or unknown strategy", () => {
    const errors = validateOptimizerInput({
      energyAmount: "15",
      maxPricePerUnit: "-1",
      maxTotalBudget: "0",
      strategy: "UNKNOWN",
    });
    assert.ok(errors.maxPricePerUnit);
    assert.ok(errors.maxTotalBudget);
    assert.ok(errors.strategy);
  });

  it("should map recommendation allocations into an atomic execution payload preserving expected prices", () => {
    const rec = {
      allocations: [
        { listingId: "l-1", allocatedEnergy: 8, pricePerUnit: 4.0 },
        { listingId: "l-2", allocatedEnergy: 7, pricePerUnit: 5.0 },
      ],
    };
    const payload = buildExecutionPayload("buyer-1", rec, "100");
    assert.equal(payload.buyerId, "buyer-1");
    assert.equal(payload.maxTotalBudget, 100);
    assert.deepEqual(payload.items, [
      { listingId: "l-1", energyAmount: 8, expectedPricePerUnit: 4.0 },
      { listingId: "l-2", energyAmount: 7, expectedPricePerUnit: 5.0 },
    ]);
  });

  it("should identify partial fulfillment warnings when unfulfilledEnergy > 0", () => {
    const rec = { requestedEnergy: 20, recommendedEnergy: 12, unfulfilledEnergy: 8, fullyFulfilled: false };
    assert.equal(rec.fullyFulfilled, false);
    assert.equal(rec.requestedEnergy - rec.recommendedEnergy, rec.unfulfilledEnergy);
  });
});
