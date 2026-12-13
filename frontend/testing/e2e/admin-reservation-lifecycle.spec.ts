import { expect, test } from "@playwright/test";

import { loginAs } from "./helpers/auth";

test("Manager can manage reservation lifecycle", async ({ page }) => {
  await loginAs(page, "manager");
  await page.goto("/reservations");

  const confirmedRow = page.locator("tr", { hasText: "Confirmed" }).first();
  await expect(confirmedRow).toBeVisible();

  await confirmedRow.getByRole("button", { name: "Reservation actions" }).click();
  await page.getByRole("menuitem", { name: "Seat Guest" }).click();
  await page.getByRole("button", { name: "Confirm" }).click();

  await expect(page.getByText(/marked as seated/i)).toBeVisible();
  await expect(page.locator("tr", { hasText: "Seated" }).first()).toBeVisible();

  const seatedRow = page.locator("tr", { hasText: "Seated" }).first();
  await seatedRow.getByRole("button", { name: "Reservation actions" }).click();
  await page.getByRole("menuitem", { name: "Mark Completed" }).click();
  await page.getByRole("button", { name: "Confirm" }).click();

  await expect(page.getByText(/marked as completed/i)).toBeVisible();
  await expect(page.locator("tr", { hasText: "Completed" }).first()).toBeVisible();
});
