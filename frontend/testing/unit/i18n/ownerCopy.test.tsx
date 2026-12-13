import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";

import { ReservationStatusCard } from "@/features/booking/components/ReservationStatusCard";
import { I18nProvider, type SupportedLocale } from "@/i18n";
import { messages } from "@/i18n/messages";
import { reservationStatusLabel } from "@/i18n/reservationStatus";

function OwnerStrings() {
  return (
    <div>
      <span>{messages.fr["language.french"]}</span>
      <span>{messages.es["language.spanish"]}</span>
    </div>
  );
}

describe("owner copy", () => {
  it("uses endonyms with accents for French and Spanish", () => {
    for (const locale of ["en", "nl", "fr", "es"] as const) {
      expect(messages[locale]["language.french"]).toBe("Français");
      expect(messages[locale]["language.spanish"]).toBe("Español");
      expect(messages[locale]["language.french"]).not.toBe("Francais");
      expect(messages[locale]["language.spanish"]).not.toBe("Espanol");
    }
  });

  it("translates reservation status chips for nl, fr, and es", () => {
    expect(reservationStatusLabel("CONFIRMED", "fr")).toBe("Confirmée");
    expect(reservationStatusLabel("SEATED", "fr")).toBe("À table");
    expect(reservationStatusLabel("COMPLETED", "fr")).toBe("Terminée");
    expect(reservationStatusLabel("NO_SHOW", "fr")).toBe("Non-présentation");
    expect(reservationStatusLabel("CANCELLED", "fr")).toBe("Annulée");

    expect(reservationStatusLabel("CONFIRMED", "es")).toBe("Confirmada");
    expect(reservationStatusLabel("SEATED", "es")).toBe("Sentada");
    expect(reservationStatusLabel("NO_SHOW", "es")).toBe("Inasistencia");

    expect(reservationStatusLabel("CONFIRMED", "nl")).toBe("Bevestigd");
    expect(reservationStatusLabel("SEATED", "nl")).toBe("Aan tafel");
    expect(reservationStatusLabel("NO_SHOW", "nl")).toBe("Niet verschenen");

    expect(reservationStatusLabel("CONFIRMED", "en")).toBe("Confirmed");
    expect(reservationStatusLabel("SEATED", "en")).toBe("Seated");
  });

  it("translates no-shows, the current shift line, required steps, and walk-ins", () => {
    expect(messages.fr["dashboard.noShows"]).toBe("Non-présentations");
    expect(messages.es["dashboard.noShows"]).toBe("Inasistencias");
    expect(messages.nl["dashboard.noShows"]).toBe("Niet verschenen");

    expect(messages.fr["dashboard.currentShift"]).toBe("Service en cours : {name} ({covers}/{max})");
    expect(messages.es["dashboard.currentShift"]).toBe("Turno actual: {name} ({covers}/{max})");
    expect(messages.nl["dashboard.currentShift"]).toBe("Huidige shift: {name} ({covers}/{max})");
    expect(messages.en["dashboard.currentShift"]).toBe("Current shift: {name} ({covers}/{max})");

    expect(messages.fr["dashboard.requiredSteps"]).toBe("{done}/{total} étapes obligatoires terminées");
    expect(messages.es["dashboard.requiredSteps"]).toBe("{done}/{total} pasos obligatorios completados");
    expect(messages.nl["dashboard.requiredSteps"]).toBe("{done}/{total} verplichte stappen voltooid");

    expect(messages.fr["dashboard.newWalkIn"]).toBe("Nouveau sans réservation");
    expect(messages.es["dashboard.newWalkIn"]).toBe("Nuevo sin reserva");
    expect(messages.nl["dashboard.newWalkIn"]).toBe("Nieuwe inloop");
    expect(messages.en["dashboard.newWalkIn"]).toBe("New Walk-in");
    expect(messages.es["dashboard.newWalkIn"]).not.toContain("walk-in");
  });

  it("shows Français and Español from the message catalog", () => {
    render(
      <I18nProvider>
        <OwnerStrings />
      </I18nProvider>
    );

    expect(screen.getByText("Français")).toBeInTheDocument();
    expect(screen.getByText("Español")).toBeInTheDocument();
    expect(screen.queryByText("Francais")).not.toBeInTheDocument();
    expect(screen.queryByText("Espanol")).not.toBeInTheDocument();
  });

  it.each<[SupportedLocale, string]>([
    ["en", "Confirmed"],
    ["nl", "Bevestigd"],
    ["fr", "Confirmée"],
    ["es", "Confirmada"]
  ])("shows the %s guest confirmation badge as %s", (locale, label) => {
    localStorage.setItem("mesaro.locale", locale);
    render(
      <I18nProvider>
        <ReservationStatusCard
          reservation={{
            confirmationCode: "RES-1",
            partySize: 2,
            date: "2026-12-14",
            time: "11:30",
            timezone: "Europe/Brussels",
            status: "CONFIRMED",
            shiftName: "Dinner",
            tableLabels: []
          }}
        />
      </I18nProvider>
    );

    expect(screen.getByText(label)).toBeInTheDocument();
    expect(screen.queryByText("CONFIRMED")).not.toBeInTheDocument();
  });
});
