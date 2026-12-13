import { expect, test } from "@playwright/test";

test("Guest can cancel their reservation", async ({ page }) => {
  const reservation = {
    confirmationCode: "RES-TEST-001",
    partySize: 2,
    date: "2026-12-20",
    time: "19:00",
    timezone: "Europe/Brussels",
    status: "CONFIRMED",
    shiftName: "Dinner",
    tableLabels: ["T1"]
  };

  let cancelled = false;
  await page.route("**/api/reservations/RES-TEST-001**", async (route) => {
    if (route.request().method() !== "GET") {
      cancelled = true;
    }
    await route.fulfill({
      status: 200,
      json: {
        success: true,
        data: cancelled ? { ...reservation, status: "CANCELLED" } : reservation
      }
    });
  });

  await page.goto("/r/test-restaurant/reservation/RES-TEST-001?cancelToken=xxx");

  await expect(page.getByText("Cancel Reservation")).toBeVisible();
  await expect(page.getByText("RES-TEST-001")).toBeVisible();

  await page.getByRole("button", { name: "Cancel Reservation" }).click();
  await page.getByRole("button", { name: "Confirm Cancellation" }).click();

  await expect(page.getByText(/Reservation cancelled successfully/i)).toBeVisible();
  await expect(page.getByText(/This reservation has been cancelled/i)).toBeVisible();
});
