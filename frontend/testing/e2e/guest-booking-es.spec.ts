import { expect, test, type Page } from "@playwright/test";

import { e2eRestaurantSlug, localDatePlusDays } from "./helpers/auth";

/**
 * Wait until public booking has applied the restaurant locale, then force Spanish
 * only when that locale is not already es (remote restaurants may not be es-ES).
 */
async function showSpanishBooking(page: Page) {
  const remote = Boolean((process.env.E2E_BASE_URL || process.env.PLAYWRIGHT_BASE_URL || "").trim());
  const language = page.locator("header select");
  await expect(language).toBeVisible();
  await expect
    .poll(async () => {
      const first = await language.inputValue();
      await page.waitForTimeout(200);
      const second = await language.inputValue();
      return first === second ? first : "";
    })
    .not.toBe("");

  if (!remote) {
    await expect(language).toHaveValue("es");
  } else if ((await language.inputValue()) !== "es") {
    await language.selectOption("es");
  }

  await expect(language).toHaveValue("es");
  await expect(page.locator("html")).toHaveAttribute("lang", "es");
}

test("Guest booking page renders in Spanish", async ({ page }) => {
  const remote = Boolean((process.env.E2E_BASE_URL || process.env.PLAYWRIGHT_BASE_URL || "").trim());
  const configuredSlug = process.env.E2E_RESTAURANT_SLUG?.trim();
  test.skip(remote && !configuredSlug, "Missing E2E_RESTAURANT_SLUG for remote smoke");

  const slug = e2eRestaurantSlug();
  await page.goto(`/r/${slug}`);
  await showSpanishBooking(page);

  await expect(page.getByText("Elige fecha y numero de personas para ver disponibilidad.")).toBeVisible();
  await expect(page.getByLabel("Fecha")).toBeVisible();
  await expect(page.getByText("Tamano del grupo")).toBeVisible();
  await expect(page.getByRole("button", { name: "Ver disponibilidad" })).toBeVisible();
  await expect(page.getByText("Impulsado por")).toBeVisible();
  await expect(page.getByRole("button", { name: "Check Availability" })).toHaveCount(0);
  await expect(page.getByText("Party Size", { exact: true })).toHaveCount(0);

  await page.getByLabel("Fecha").fill(localDatePlusDays(1));
  await page.getByRole("combobox").last().click();
  await page.getByRole("option", { name: "2", exact: true }).click();
  await page.getByRole("button", { name: "Ver disponibilidad" }).click();

  await expect(page.getByRole("heading", { name: "Elige un horario" })).toBeVisible();
  const availableSlot = page.getByRole("button", { name: /disponible/i }).first();
  await expect(availableSlot).toBeVisible();
  await expect(page.getByRole("button", { name: /\bavailable\b/i })).toHaveCount(0);

  await availableSlot.click();

  await expect(page.getByText("Temporizador de bloqueo:")).toBeVisible();
  await expect(page.getByRole("heading", { name: "Datos del cliente" })).toBeVisible();
  await expect(page.getByLabel("Nombre")).toBeVisible();
  await expect(page.getByLabel("Correo")).toBeVisible();
  await expect(page.getByLabel("Telefono (opcional)")).toBeVisible();
  await expect(page.getByRole("button", { name: "Confirmar reserva" })).toBeVisible();
  await expect(page.getByRole("button", { name: "Confirm Reservation" })).toHaveCount(0);
  await expect(page.getByText("Hold Timer:")).toHaveCount(0);
});
