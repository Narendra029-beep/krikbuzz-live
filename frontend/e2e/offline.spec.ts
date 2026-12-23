import { test, expect } from "@playwright/test";

test("production shell reloads offline and recovers contiguous live scores", async ({
  page,
  context,
}) => {
  test.skip(
    !process.env.WEB_BASE_URL,
    "Requires production build with service worker; set WEB_BASE_URL",
  );
  await page.goto("/");
  await expect(page.getByLabel("Live score")).toBeVisible({ timeout: 30000 });
  await page.evaluate(async () => {
    await navigator.serviceWorker.ready;
  });
  await page.reload();
  await expect
    .poll(() =>
      page.evaluate(() => Boolean(navigator.serviceWorker.controller)),
    )
    .toBe(true);
  const before = await page.evaluate(
    () =>
      JSON.parse(localStorage.getItem("krikbuzz-score-v1") ?? "null")?.seq ?? 0,
  );
  await context.setOffline(true);
  await page.reload();
  await expect(page.getByLabel("Live score")).toBeVisible();
  await expect(page.getByRole("status")).toContainText("Offline");
  expect(
    await page.evaluate(
      () =>
        JSON.parse(localStorage.getItem("krikbuzz-score-v1") ?? "null")?.seq,
    ),
  ).toBe(before);
  await page.waitForTimeout(4500);
  await context.setOffline(false);
  await expect(page.getByRole("status")).toHaveText("Live connection", {
    timeout: 30000,
  });
  await expect
    .poll(
      () =>
        page.evaluate(
          () =>
            JSON.parse(localStorage.getItem("krikbuzz-score-v1") ?? "null")
              ?.seq ?? 0,
        ),
      { timeout: 30000 },
    )
    .toBeGreaterThan(before);
  const cachedPaths = await page.evaluate(async () => {
    const names = await caches.keys();
    const paths: string[] = [];
    for (const name of names) {
      const cache = await caches.open(name);
      for (const req of await cache.keys())
        paths.push(new URL(req.url).pathname);
    }
    return paths;
  });
  expect(cachedPaths.some((path) => path.startsWith("/api/"))).toBe(false);
});
