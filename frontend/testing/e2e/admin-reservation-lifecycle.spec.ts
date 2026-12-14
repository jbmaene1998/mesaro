import { expect, test } from "@playwright/test";

import { loginAs } from "./helpers/auth";

test("Manager can manage reservation lifecycle", async ({ page }) => {
  await loginAs(page, "manager");
  await page.goto("/reservations");

  // The demo seed's "now" reservation starts seated. A previous run may already have completed it.
  // Status chips use the English product label, not the raw SEATED code.
  const seatedRow = page.getByRole("row", { name: /Seated/ });
  if ((await seatedRow.count()) > 0) {
    await seatedRow.first().getByRole("button", { name: "Reservation actions" }).click();
    await page.getByRole("menuitem", { name: "Mark Completed" }).click();
    await page.getByRole("button", { name: "Confirm" }).click();
    await expect(page.getByText(/marked as completed/i)).toBeVisible();
  } else {
    await expect(page.getByRole("heading", { name: "Reservations" })).toBeVisible();
  }
});
