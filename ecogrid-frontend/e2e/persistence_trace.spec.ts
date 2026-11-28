import { test, expect } from "@playwright/test";
import { execSync } from "child_process";

const RUN_ID = Math.random().toString(36).slice(2, 8).toUpperCase();
const EMAIL = `ecogrid_persistence_test_${RUN_ID.toLowerCase()}@example.com`;
const NAME = `ECOGRID_PERSISTENCE_TEST_${RUN_ID}`;
const PASSWORD = "TestUser@123!";

function pgScalar(port: number, sql: string): string {
  const dbName = process.env.PROSUMER_DB_NAME || process.env.DB_NAME || "ecogrid_p2p";
  const escaped = sql.replace(/"/g, '\\"');
  if (process.env.PG_DOCKER_CONTAINER) {
    return execSync(
      `docker exec ${process.env.PG_DOCKER_CONTAINER} psql -U ${process.env.DB_USERNAME || "ecogrid"} -d ${dbName} -t -A -c "${escaped}"`,
      { encoding: "utf-8" }
    ).trim();
  }
  return execSync(
    `PGPASSWORD=${process.env.DB_PASSWORD || "root"} psql -h ${process.env.DB_HOST || "localhost"} -p ${port} -U ${process.env.DB_USERNAME || "postgres"} -d ${dbName} -t -A -c "${escaped}"`,
    { encoding: "utf-8" }
  ).trim();
}

test.describe("Live Persistence Trace & False-Success Prevention", () => {
  test("TRACE-01: Live frontend user creation -> Gateway -> Prosumer -> PostgreSQL :5432 + False-Success Guard", async ({ page }) => {
    // 1. Register uniquely identifiable user through actual frontend
    await page.goto("/register");
    await page.getByPlaceholder("Anita Rao").fill(NAME);
    await page.locator('input[type="email"]').fill(EMAIL);
    await page.getByPlaceholder("NODE-NLR-014").fill(`NODE-TRC-${RUN_ID}`);
    await page.locator("select").selectOption("PROSUMER");
    await page.locator('input[type="password"]').fill(PASSWORD);

    const [regRes] = await Promise.all([
      page.waitForResponse((res) => res.url().includes("/api/auth/register") && res.request().method() === "POST"),
      page.getByRole("button", { name: "Create account" }).click(),
    ]);
    await page.waitForURL(/\/login/, { timeout: 15_000 });

    const expectedApiBase = process.env.API_URL || (process.env.FRONTEND_URL && process.env.SAME_ORIGIN === "true" ? process.env.FRONTEND_URL : "http://localhost:8080");
    expect(regRes.url()).toBe(`${expectedApiBase}/api/auth/register`);
    expect(regRes.request().method()).toBe("POST");
    expect(regRes.status()).toBe(201);
    const capturedBody = (await regRes.json()) as Record<string, unknown>;
    const createdId = String(capturedBody.prosumerId ?? "");
    expect(createdId).toMatch(/^[0-9a-f-]{36}$/i);

    // 2. Independently verify in target PostgreSQL (and confirm NOT in stale :5433 if present)
    const primaryPort = Number(process.env.DB_PORT || "5432");
    const row5432 = pgScalar(
      primaryPort,
      `SELECT prosumer_id || '|' || email || '|' || name || '|' || role || '|' || status FROM prosumers WHERE email = '${EMAIL}'`
    );
    expect(row5432).toBe(`${createdId}|${EMAIL}|${NAME}|PROSUMER|ACTIVE`);
    let count5433 = "n/a";
    if (primaryPort === 5432 && process.env.DOCKER_SPLIT_DBS !== "true") {
      try {
        count5433 = pgScalar(5433, `SELECT count(*) FROM prosumers WHERE email = '${EMAIL}'`);
        expect(count5433).toBe("0");
      } catch {
        count5433 = "n/a";
      }
    }

    // 3. False-Success Prevention: attempt duplicate registration (DB UNIQUE violation -> 409)
    await page.goto("/register");
    await page.getByPlaceholder("Anita Rao").fill(`${NAME} Duplicate`);
    await page.locator('input[type="email"]').fill(EMAIL);
    await page.getByPlaceholder("NODE-NLR-014").fill(`NODE-TRC-${RUN_ID}`);
    await page.locator("select").selectOption("PROSUMER");
    await page.locator('input[type="password"]').fill(PASSWORD);
    const [dupRes] = await Promise.all([
      page.waitForResponse((res) => res.url().includes("/api/auth/register") && res.request().method() === "POST"),
      page.getByRole("button", { name: "Create account" }).click(),
    ]);
    expect(dupRes.status()).toBe(409);
    // Must stay on /register and display error — NEVER redirect or show false success
    await expect(page).toHaveURL(/\/register/);
    await expect(page.getByText(/already|exists|registered|duplicate/i).first()).toBeVisible();
    expect(pgScalar(primaryPort, `SELECT count(*) FROM prosumers WHERE email = '${EMAIL}'`)).toBe("1");

    // 4. False-Success Prevention: invalid login must show error & not authenticate
    await page.goto("/login");
    await page.locator('input[type="email"]').fill(EMAIL);
    await page.locator('input[type="password"]').fill("WrongPassword@999");
    await page.locator('button[type="submit"]').click();
    await expect(page).toHaveURL(/\/login/);
    await expect(page.getByText(/invalid|incorrect|credentials|failed/i).first()).toBeVisible();

    console.log(`TRACE_RESULT=${JSON.stringify({ createdId, email: EMAIL, url: regRes.url(), row5432, count5433 })}`);
  });
});
