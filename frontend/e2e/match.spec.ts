import { test, expect } from "@playwright/test";
const sizes = [
  { width: 360, height: 800 },
  { width: 390, height: 844 },
  { width: 768, height: 1024 },
  { width: 1366, height: 768 },
  { width: 1920, height: 1080 },
];
for (const size of sizes)
  test(`live match responsive ${size.width}x${size.height}`, async ({
    page,
  }) => {
    const errors: string[] = [];
    page.on("pageerror", (error) => errors.push(error.message));
    await page.setViewportSize(size);
    await page.goto("/");
    await expect(
      page.getByRole("heading", { name: "Every ball. Every emotion." }),
    ).toBeVisible();
    await expect(page.getByLabel("Live score")).toBeVisible({ timeout: 20000 });
    await expect(page.getByRole("status")).toHaveText("Live connection", {
      timeout: 15000,
    });
    await page.screenshot({
      path: `../artifacts/screenshots/match-${size.width}x${size.height}.png`,
      fullPage: true,
    });
    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth > window.innerWidth,
    );
    expect(overflow).toBe(false);
    expect(errors).toEqual([]);
  });
test("guest questions, tabs, signup and persisted live score", async ({
  page,
}) => {
  await page.goto("/");
  await expect(page.getByLabel("Live score")).toBeVisible({ timeout: 20000 });
  await page.getByRole("button", { name: "Who is the top scorer?" }).click();
  await expect(page.locator(".ask-answer")).toBeVisible({ timeout: 20000 });
  await page.getByRole("button", { name: "Scorecard", exact: true }).click();
  await expect(
    page.getByRole("columnheader", { name: "Batter", exact: true }),
  ).toBeVisible();
  await page
    .getByRole("button", { name: "Predictions", exact: true })
    .first()
    .click();
  await expect(
    page.getByRole("link", { name: "Sign in to make your call" }),
  ).toBeVisible();
  await page.goto("/signup");
  const unique = `fan-${Date.now()}@example.com`;
  await page.getByLabel("Your name").fill("Browser Cricket Fan");
  await page.getByLabel("Email address").fill(unique);
  await page.getByLabel(/Password/).fill("BrowserTestFan123!");
  await page.getByRole("button", { name: "Create fan account" }).click();
  await expect(page).toHaveURL("/");
  await expect(page.getByRole("link", { name: /Browser/ })).toBeVisible();
  await expect
    .poll(() =>
      page.evaluate(
        () =>
          JSON.parse(localStorage.getItem("krikbuzz-score-v1") ?? "null")
            ?.seq ?? 0,
      ),
    )
    .toBeGreaterThan(0);
});
