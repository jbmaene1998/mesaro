import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

import { e2eRestaurantSlug, loginAs } from "./helpers/auth";

/**
 * Fails on serious or critical WCAG 2.1/2.2 AA violations other than color-contrast.
 * Contrast is covered by the separate colour-usage change, which removes this exclusion.
 */
async function expectNoSeriousViolations(page: Page, name: string) {
  const results = await new AxeBuilder({ page })
    .withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa", "wcag22aa"])
    .disableRules(["color-contrast"])
    .analyze();
  const blocking = results.violations.filter((violation) => violation.impact === "serious" || violation.impact === "critical");
  const summary = blocking.map((violation) => `${violation.id} (${violation.nodes.length})`).join(", ");
  expect(blocking, `${name}: ${summary}`).toEqual([]);
}

test.describe("axe WCAG AA", () => {
  test.skip(({ browserName }) => browserName !== "chromium", "axe runs in Chromium");
  test.use({ baseURL: "http://localhost:3000" });

  test("public pages have no serious or critical violations", async ({ page }) => {
    const slug = e2eRestaurantSlug();
    const paths = [
      ["landing", "/"],
      ["signup", "/register"],
      ["login", "/login"],
      ["public-booking", `/r/${slug}?lang=en`],
      ["widget", `/embed/${slug}?lang=en`],
      ["cancel-missing-token", `/r/${slug}/reservation/DEMO-CAN-001?lang=en`],
      ["billing-cancel", "/billing/cancel"],
      ["billing-success", "/billing/success"]
    ] as const;

    for (const [name, path] of paths) {
      await page.goto(path);
      await page.waitForLoadState("networkidle");
      await expectNoSeriousViolations(page, name);
    }
  });

  test("authenticated pages have no serious or critical violations", async ({ page }) => {
    await loginAs(page, "owner");
    const paths = [
      ["onboarding", "/onboarding"],
      ["dashboard", "/dashboard"],
      ["bookings", "/reservations"],
      ["floor", "/tables"],
      ["timeline", "/timeline"],
      ["settings", "/settings"],
      ["billing", "/settings/billing"]
    ] as const;

    for (const [name, path] of paths) {
      await page.goto(path);
      await page.waitForLoadState("networkidle");
      await expectNoSeriousViolations(page, name);
    }
  });
});
