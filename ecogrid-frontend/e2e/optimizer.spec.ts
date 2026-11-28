import { test, expect, Page } from "@playwright/test";

const DEMO_PASSWORD = "Password@123";

async function loginViaUI(page: Page, email: string, password: string) {
  await page.goto("/login");
  await page.locator('input[type="email"]').fill(email);
  await page.locator('input[type="password"]').fill(password);
  await page.locator('button[type="submit"]').click();
  await page.waitForURL((url) => !url.pathname.includes("/login"), { timeout: 15_000 });
}

test.describe("Phase 3 — Smart Energy Optimizer E2E Journey", () => {
  test("OPT-01: BUYER generates deterministic recommendations across strategies and inspects explanations", async ({ page }) => {
    await loginViaUI(page, "buyer@example.com", DEMO_PASSWORD);
    await expect(page).toHaveURL(/\/buyer/);

    // Navigate via Marketplace CTA or direct route
    await page.goto("/buyer/optimizer");
    await expect(page.getByText(/EcoGrid Smart Energy Optimizer/i)).toBeVisible();

    // Validate client-side guard on invalid energy input
    await page.locator("#optimizer-energy").fill("0");
    await page.getByRole("button", { name: /Generate recommendation/i }).click();
    await expect(page.getByText(/Enter a positive energy requirement/i)).toBeVisible();

    // Request a 15 kWh LOWEST_COST recommendation
    await page.locator("#optimizer-energy").fill("15");
    await page.locator("#optimizer-strategy").selectOption("LOWEST_COST");
    await page.getByRole("button", { name: /Generate recommendation/i }).click();

    await expect(page.getByText(/Why this plan was recommended/i)).toBeVisible({ timeout: 15_000 });
    await expect(page.getByText(/Strategy:\s*LOWEST_COST/)).toBeVisible();

    // Switch to BALANCED strategy and refresh
    await page.locator("#optimizer-strategy").selectOption("BALANCED");
    await page.getByRole("button", { name: /Generate recommendation/i }).click();
    await expect(page.getByText(/Strategy:\s*BALANCED/)).toBeVisible({ timeout: 15_000 });
  });
});
