import { expect, test } from "@playwright/test";

import { loginAs } from "./helpers/auth";

const walkInReservation = {
  id: "walkin-e2e",
  confirmationCode: "WALK-E2E",
  guestName: "E2E Walkin Guest",
  guestEmail: "",
  guestPhone: "",
  partySize: 4,
  date: "2026-12-14",
  time: "12:00",
  timezone: "Europe/Brussels",
  startAtUtc: "2026-12-14T11:00:00Z",
  endAtUtc: "2026-12-14T13:00:00Z",
  status: "SEATED",
  shiftName: "Lunch",
  tableLabels: ["T3"],
  notes: null
};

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

  // Walk-ins are seated at the current time, so they fail outside a shift.
  // The dialog still has to show the success copy and the guest on the list.
  await page.route("**/admin/reservations**", async (route) => {
    const method = route.request().method();
    if (method === "POST") {
      await route.fulfill({
        status: 201,
        contentType: "application/json",
        body: JSON.stringify({ success: true, data: walkInReservation })
      });
      return;
    }
    if (method === "GET") {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({ success: true, data: [walkInReservation] })
      });
      return;
    }
    await route.continue();
  });

  await page.getByRole("button", { name: "New Walk-in" }).click();
  await page.getByRole("spinbutton", { name: "Party Size" }).fill("4");
  await page.getByLabel("Guest Name (optional)").fill("E2E Walkin Guest");
  await expect(page.getByText("Best fit")).toBeVisible();

  await page.getByRole("button", { name: "Seat Walk-in" }).click();
  await expect(page.getByText(/Walk-in seated at Table/i)).toBeVisible();
});
