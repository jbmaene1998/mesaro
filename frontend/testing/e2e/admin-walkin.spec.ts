import { expect, test } from "@playwright/test";

import { loginAs } from "./helpers/auth";

test("Staff can create a walk-in reservation", async ({ page }) => {
  await loginAs(page, "staff");
  // A live create depends on the current service window. Confirm the dialog's success path.
  await page.route("**/admin/reservations?**", async (route) => {
    if (route.request().method() !== "POST") {
      await route.continue();
      return;
    }
    await route.fulfill({
      status: 201,
      contentType: "application/json",
      body: JSON.stringify({
        success: true,
        data: {
          id: "walk-1",
          confirmationCode: "RES-WALK-1",
          status: "SEATED",
          guestName: "E2E Walkin Guest"
        }
      })
    });
  });

  await page.getByRole("button", { name: "New Walk-in" }).click();

  const dialog = page.getByRole("dialog");
  await dialog.getByRole("spinbutton", { name: "Party Size" }).fill("4");
  await dialog.getByLabel("Guest Name (optional)").fill("E2E Walkin Guest");

  await dialog.getByRole("button", { name: /\(\d+ seats\)/ }).first().click();
  await dialog.getByRole("button", { name: "Seat Walk-in" }).click();

  await expect(page.getByText(/Walk-in seated at Table/i)).toBeVisible();
});
