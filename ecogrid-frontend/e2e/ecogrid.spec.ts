import { test, expect, Page } from "@playwright/test";
import { execSync } from "child_process";

const RUN_ID = Math.random().toString(36).slice(2, 8).toUpperCase();
const PREFIX = `ECOGRID_TEST_PW_${RUN_ID}`;
const SELLER_EMAIL = `${PREFIX.toLowerCase()}_seller@example.com`;
const BUYER_EMAIL = `${PREFIX.toLowerCase()}_buyer@example.com`;
const PASSWORD = "TestUser@123!";
const DEMO_PASSWORD = "Password@123";

function resolveDbName(sql: string): string {
  if (process.env.DOCKER_SPLIT_DBS !== "true") {
    return process.env.DB_NAME || "ecogrid_p2p";
  }
  const lower = sql.toLowerCase();
  if (lower.includes("from telemetry")) return "ecogrid_telemetry";
  if (lower.includes("from energy_listings") || lower.includes("from trades")) return "ecogrid_matching";
  if (lower.includes("from settlements") || lower.includes("from settlement_outbox") || lower.includes("from wallets") || lower.includes("from wallet_transactions")) return "ecogrid_settlement";
  return "ecogrid_prosumer";
}

function pgScalar(sql: string): string {
  const dbName = resolveDbName(sql);
  const escaped = sql.replace(/"/g, '\\"');
  if (process.env.PG_DOCKER_CONTAINER) {
    return execSync(
      `docker exec ${process.env.PG_DOCKER_CONTAINER} psql -U ${process.env.DB_USERNAME || "ecogrid"} -d ${dbName} -t -A -c "${escaped}"`,
      { encoding: "utf-8" }
    ).trim();
  }
  return execSync(
    `PGPASSWORD=${process.env.DB_PASSWORD || "root"} psql -h ${process.env.DB_HOST || "localhost"} -p ${process.env.DB_PORT || "5432"} -U ${process.env.DB_USERNAME || "postgres"} -d ${dbName} -t -A -c "${escaped}"`,
    { encoding: "utf-8" }
  ).trim();
}

async function loginViaUI(page: Page, email: string, password: string) {
  await page.goto("/login");
  await page.locator('input[type="email"]').fill(email);
  await page.locator('input[type="password"]').fill(password);
  await page.locator('button[type="submit"]').click();
  await page.waitForURL((url) => !url.pathname.includes("/login"), { timeout: 15_000 });
}

async function logoutViaUI(page: Page) {
  await page.evaluate(() => localStorage.clear());
  await page.goto("/login");
}

test.describe.serial("EcoGrid P2P Full-Stack Browser E2E + PostgreSQL Verification", () => {
  let sellerId = "";
  let buyerId = "";
  let listingId = "";
  let tradeId = "";

  test("UI-01: Register PROSUMER & BUYER via UI and verify PostgreSQL persistence", async ({ page }) => {
    // Register PROSUMER
    await page.goto("/register");
    await page.getByPlaceholder("Anita Rao").fill(`${PREFIX} Seller`);
    await page.locator('input[type="email"]').fill(SELLER_EMAIL);
    await page.getByPlaceholder("NODE-NLR-014").fill(`NODE-PW-${RUN_ID}-S`);
    await page.locator("select").selectOption("PROSUMER");
    await page.locator('input[type="password"]').fill(PASSWORD);
    await page.getByRole("button", { name: "Create account" }).click();
    await page.waitForURL(/\/login/, { timeout: 15_000 });

    sellerId = pgScalar(`SELECT prosumer_id FROM prosumers WHERE email = '${SELLER_EMAIL}'`);
    expect(sellerId).toMatch(/^[0-9a-f-]{36}$/i);
    expect(pgScalar(`SELECT role FROM prosumers WHERE prosumer_id = '${sellerId}'`)).toBe("PROSUMER");

    // Register BUYER
    await page.goto("/register");
    await page.getByPlaceholder("Anita Rao").fill(`${PREFIX} Buyer`);
    await page.locator('input[type="email"]').fill(BUYER_EMAIL);
    await page.getByPlaceholder("NODE-NLR-014").fill(`NODE-PW-${RUN_ID}-B`);
    await page.locator("select").selectOption("BUYER");
    await page.locator('input[type="password"]').fill(PASSWORD);
    await page.getByRole("button", { name: "Create account" }).click();
    await page.waitForURL(/\/login/, { timeout: 15_000 });

    buyerId = pgScalar(`SELECT prosumer_id FROM prosumers WHERE email = '${BUYER_EMAIL}'`);
    expect(buyerId).toMatch(/^[0-9a-f-]{36}$/i);
    expect(pgScalar(`SELECT role FROM prosumers WHERE prosumer_id = '${buyerId}'`)).toBe("BUYER");
  });

  test("UI-02: PROSUMER telemetry submission, listing creation, profile update & reload persistence", async ({ page }) => {
    await loginViaUI(page, SELLER_EMAIL, PASSWORD);
    await expect(page).toHaveURL(/\/prosumer/);

    // Submit telemetry via UI
    await page.goto("/prosumer/telemetry");
    const numInputs = page.locator('input[type="number"]');
    await numInputs.nth(0).fill("24.5");
    await numInputs.nth(1).fill("4.5");
    await page.locator('button[type="submit"]').first().click();

    await expect.poll(() =>
      pgScalar(`SELECT count(*) FROM telemetry WHERE prosumer_id = '${sellerId}' AND energy_generated = 24.500`)
    ).toBe("1");

    await page.reload();
    await expect(page.getByText(/24\.5/).first()).toBeVisible();

    // Create energy listing via UI (cheapest 2-decimal price 0.02 so HTML5 step="0.01" passes & matching hits it)
    await page.goto("/prosumer/sell");
    const sellInputs = page.locator('input[type="number"]');
    await sellInputs.nth(0).fill("15");
    await sellInputs.nth(1).fill("0.02");
    await page.getByRole("button", { name: "Create listing" }).click();

    await expect.poll(() =>
      pgScalar(`SELECT count(*) FROM energy_listings WHERE seller_id = '${sellerId}' AND listing_status = 'ACTIVE'`)
    ).toBe("1");
    listingId = pgScalar(`SELECT listing_id FROM energy_listings WHERE seller_id = '${sellerId}' AND listing_status = 'ACTIVE' LIMIT 1`);

    // Verify listing visible on /prosumer/listings after reload
    await page.goto("/prosumer/listings");
    await page.reload();
    await expect(page.getByText(/15/).first()).toBeVisible();

    // Update profile via UI and verify DB + reload
    await page.goto("/prosumer/profile");
    const nameInput = page.locator("form input").first();
    await nameInput.fill(`${PREFIX} Seller Renamed`);
    await page.locator('button[type="submit"]').first().click();

    await expect.poll(() =>
      pgScalar(`SELECT name FROM prosumers WHERE prosumer_id = '${sellerId}'`)
    ).toBe(`${PREFIX} Seller Renamed`);

    await page.reload();
    await expect(page.locator("form input").first()).toHaveValue(`${PREFIX} Seller Renamed`);
    await logoutViaUI(page);
  });

  test("UI-03: BUYER wallet deposit, marketplace purchase, transfer, PROSUMER settlement & DB sync", async ({ page }) => {
    await loginViaUI(page, BUYER_EMAIL, PASSWORD);
    await expect(page).toHaveURL(/\/buyer/);

    // Deposit simulated INR via /buyer/wallet
    await page.goto("/buyer/wallet");
    await page.locator("#depositAmount").fill("200");
    await page.locator('button[type="submit"]').first().click();

    await expect.poll(() =>
      pgScalar(`SELECT COALESCE((SELECT balance::text FROM wallets WHERE owner_id = '${buyerId}'), '0')`)
    ).toBe("200.00");

    await page.reload();
    await expect(page.getByText(/200\.00/).first()).toBeVisible();

    // Buy 10 kWh from marketplace via /buyer/marketplace (filter to our exact listingId)
    await page.goto("/buyer/marketplace");
    await page.getByPlaceholder("Search by listing or seller ID").fill(listingId);
    await page.getByRole("button", { name: "Buy energy" }).first().click();
    const dialogInputs = page.locator('form input[type="number"]');
    await dialogInputs.nth(0).fill("10");
    await dialogInputs.nth(1).fill("0.05");
    await page.getByRole("button", { name: "Confirm purchase" }).click();

    await expect.poll(() =>
      pgScalar(`SELECT count(*) FROM trades WHERE buyer_id = '${buyerId}'`)
    ).toBe("1");
    tradeId = pgScalar(`SELECT trade_id FROM trades WHERE buyer_id = '${buyerId}' LIMIT 1`);

    // Mark energy transferred via /buyer/trades
    await page.goto(`/buyer/trades?tradeId=${tradeId}`);
    await page.getByRole("button", { name: "Mark energy transferred" }).click();

    await expect.poll(() =>
      pgScalar(`SELECT trade_status FROM trades WHERE trade_id = '${tradeId}'`)
    ).toBe("TRANSFER");
    await logoutViaUI(page);

    // Log in as PROSUMER seller and settle the trade via /prosumer/settlements
    await loginViaUI(page, SELLER_EMAIL, PASSWORD);
    await page.goto(`/prosumer/settlements?tradeId=${tradeId}`);
    await page.locator('button[type="submit"]').first().click();

    await expect.poll(() =>
      pgScalar(`SELECT trade_status FROM trades WHERE trade_id = '${tradeId}'`),
      { timeout: 15_000 }
    ).toBe("SETTLED");

    // Independent PostgreSQL verification: settlement SETTLED, outbox DELIVERED, buyer debit == seller credit
    expect(pgScalar(`SELECT settlement_status FROM settlements WHERE trade_id = '${tradeId}'`)).toBe("SETTLED");
    expect(pgScalar(`SELECT status FROM settlement_outbox WHERE trade_id = '${tradeId}'`)).toBe("DELIVERED");
    const buyerBal = parseFloat(pgScalar(`SELECT balance FROM wallets WHERE owner_id = '${buyerId}'`));
    const sellerBal = parseFloat(pgScalar(`SELECT balance FROM wallets WHERE owner_id = '${sellerId}'`));
    expect(buyerBal).toBeLessThan(200.0);
    expect(sellerBal).toBeGreaterThan(0.0);
    expect(Number((200.0 - buyerBal).toFixed(2))).toBe(Number(sellerBal.toFixed(2)));

    // Verify seller wallet reflects credit after reload
    await page.goto("/prosumer/wallet");
    await page.reload();
    await expect(page.getByText(sellerBal.toFixed(2)).first()).toBeVisible();
    await logoutViaUI(page);

    // Log back in as BUYER and verify /buyer/transactions and /buyer/wallet reflect the settlement
    await loginViaUI(page, BUYER_EMAIL, PASSWORD);
    await page.goto("/buyer/transactions");
    await expect(page.getByText(/Settled/i).first()).toBeVisible();
    await page.goto("/buyer/wallet");
    await page.reload();
    await expect(page.getByText(buyerBal.toFixed(2)).first()).toBeVisible();
    await logoutViaUI(page);
  });

  test("UI-04: OPERATOR monitoring views load live DB data & enforce role boundaries", async ({ page }) => {
    await loginViaUI(page, "operator@example.com", DEMO_PASSWORD);
    await expect(page).toHaveURL(/\/operator/);

    await page.goto("/operator/telemetry");
    await expect(page.getByText(/total readings/i).first()).toBeVisible();

    await page.goto("/operator/settlements");
    await expect(page.locator("tbody").getByText(/Settled/i).first()).toBeVisible();

    // Operator cannot access /admin/users
    await page.goto("/admin/users");
    await expect(page).toHaveURL(/\/403/);
    await logoutViaUI(page);
  });

  test("UI-05: ADMIN users pagination, audit logs attribution & service health", async ({ page }) => {
    await loginViaUI(page, "admin@example.com", DEMO_PASSWORD);
    await expect(page).toHaveURL(/\/admin/);

    await page.goto("/admin/users");
    await expect(page.getByText(/total users/i).first()).toBeVisible();

    await page.goto("/admin/security");
    await expect(page.getByText(/total events/i).first()).toBeVisible();

    await page.goto("/admin/service-health");
    await expect(page.getByText(/UP/i).first()).toBeVisible();
    await logoutViaUI(page);
  });

  test.afterAll(async () => {
    if (!listingId) return;
    const apiBase = process.env.API_URL || process.env.FRONTEND_URL || "http://localhost:8080";
    const loginRes = await fetch(`${apiBase}/api/auth/login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email: "admin@example.com", password: DEMO_PASSWORD }),
    });
    if (!loginRes.ok) return;
    const { token } = (await loginRes.json()) as { token: string };
    await fetch(`${apiBase}/api/matching/listings/${listingId}`, {
      method: "DELETE",
      headers: { Authorization: `Bearer ${token}` },
    });
  });
});
