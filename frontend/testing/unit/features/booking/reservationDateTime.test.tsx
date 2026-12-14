import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";

import { ReservationStatusCard } from "@/features/booking/components/ReservationStatusCard";
import { formatGuestReservationDateTime } from "@/features/booking/reservationDateTime";
import { I18nProvider } from "@/i18n";
import type { SupportedLocale } from "@/i18n";

const BRUSSELS = "Europe/Brussels";

function guestReservation(date: string, time: string) {
  return {
    confirmationCode: "RES-1",
    partySize: 2,
    date,
    time,
    timezone: BRUSSELS,
    status: "CONFIRMED" as const,
    shiftName: "Dinner",
    tableLabels: []
  };
}

describe("formatGuestReservationDateTime", () => {
  it("keeps a winter Brussels booking on the restaurant wall clock", () => {
    // 11:30 CET is 10:30 UTC. Treating 11:30 as UTC and formatting in Brussels yields 12:30.
    expect(formatGuestReservationDateTime({
      date: "2026-12-14",
      time: "11:30",
      timezone: BRUSSELS,
      locale: "en"
    })).toBe("December 14th, 2026 11:30 AM GMT+1");
  });

  it("keeps a summer Brussels booking on the restaurant wall clock", () => {
    // 11:30 CEST is 09:30 UTC. The double conversion shows 1:30 PM.
    expect(formatGuestReservationDateTime({
      date: "2026-07-14",
      time: "11:30:00",
      timezone: BRUSSELS,
      locale: "en"
    })).toBe("July 14th, 2026 11:30 AM GMT+2");
  });

  it("keeps the local time on both sides of the March DST spring-forward", () => {
    expect(formatGuestReservationDateTime({
      date: "2026-03-29",
      time: "01:30",
      timezone: BRUSSELS,
      locale: "en"
    })).toBe("March 29th, 2026 1:30 AM GMT+1");

    expect(formatGuestReservationDateTime({
      date: "2026-03-29",
      time: "03:30",
      timezone: BRUSSELS,
      locale: "en"
    })).toBe("March 29th, 2026 3:30 AM GMT+2");
  });

  it("keeps the repeated fall-back hour on the restaurant wall clock", () => {
    // 02:30 on 25 Oct 2026 happens twice. The confirmation payload has only the
    // wall clock, so the first occurrence (still GMT+2) is shown, not 3:30.
    expect(formatGuestReservationDateTime({
      date: "2026-10-25",
      time: "02:30",
      timezone: BRUSSELS,
      locale: "en"
    })).toBe("October 25th, 2026 2:30 AM GMT+2");
  });

  it("keeps a winter time that is still the previous day in UTC", () => {
    // 00:30 CET on 14 Dec is 23:30 UTC on 13 Dec. Double conversion shows 1:30 AM.
    expect(formatGuestReservationDateTime({
      date: "2026-12-14",
      time: "00:30",
      timezone: BRUSSELS,
      locale: "en"
    })).toBe("December 14th, 2026 12:30 AM GMT+1");
  });

  it("keeps a summer time that is still the previous day in UTC", () => {
    // 00:30 CEST on 14 Jul is 22:30 UTC on 13 Jul.
    expect(formatGuestReservationDateTime({
      date: "2026-07-14",
      time: "00:30",
      timezone: BRUSSELS,
      locale: "en"
    })).toBe("July 14th, 2026 12:30 AM GMT+2");
  });

  it("keeps the October midnight-crossing booking on the local date", () => {
    // 00:30 CEST on 25 Oct is 22:30 UTC on 24 Oct.
    expect(formatGuestReservationDateTime({
      date: "2026-10-25",
      time: "00:30",
      timezone: BRUSSELS,
      locale: "en"
    })).toBe("October 25th, 2026 12:30 AM GMT+2");
  });

  it.each<[SupportedLocale, string]>([
    ["fr", "14 décembre 2026 11:30 UTC+1"],
    ["es", "14 de diciembre de 2026 11:30 CET"],
    ["nl", "14 december 2026 11:30 CET"]
  ])("formats the winter booking in the %s UI locale", (locale, expected) => {
    expect(formatGuestReservationDateTime({
      date: "2026-12-14",
      time: "11:30",
      timezone: BRUSSELS,
      locale
    })).toBe(expected);
  });
});

describe("ReservationStatusCard", () => {
  it("shows the restaurant-local time in French on a French screen", () => {
    localStorage.setItem("mesaro.locale", "fr");
    render(
      <I18nProvider>
        <ReservationStatusCard reservation={guestReservation("2026-12-14", "11:30")} />
      </I18nProvider>
    );

    expect(screen.getByText(/14 décembre 2026 11:30 UTC\+1/)).toBeInTheDocument();
    expect(screen.queryByText(/December 14th, 2026 12:30 PM/)).not.toBeInTheDocument();
  });
});
