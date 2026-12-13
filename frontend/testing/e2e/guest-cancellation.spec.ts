import { expect, test } from "@playwright/test";

test("Guest can cancel their reservation", async ({ page }) => {
  let status = "CONFIRMED";
  const reservation = {
    confirmationCode: "RES-TEST-001",
    partySize: 2,
    date: "2026-12-20",
    time: "19:00",
    timezone: "Europe/Brussels",
    shiftName: "Dinner",
    tableLabels: ["T1"]
  };
  await page.route("**/api/reservations/RES-TEST-001**", route => {
    if (route.request().url().includes("/cancel")) {
      status = "CANCELLED";
    }
    return route.fulfill({
      status: 200,
      json: { success: true, data: { ...reservation, status } }
    });
  });
  await page.goto("/r/test-restaurant/reservation/RES-TEST-001?cancelToken=xxx&lang=en");

  await expect(page.getByText("Cancel Reservation")).toBeVisible();
  await expect(page.getByText("RES-TEST-001")).toBeVisible();

  await page.getByRole("button", { name: "Cancel Reservation" }).click();
  await page.getByRole("button", { name: "Confirm Cancellation" }).click();

  await expect(page.getByText(/This reservation has been cancelled/i)).toBeVisible();
});
