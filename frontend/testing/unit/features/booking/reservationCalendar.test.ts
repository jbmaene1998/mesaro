import { describe, expect, it } from "vitest";

import { buildReservationIcs } from "@/features/booking/reservationCalendar";

const BRUSSELS = "Europe/Brussels";

function ics(date: string, time: string) {
  return buildReservationIcs({
    confirmationCode: "RES-1",
    restaurantName: "Bonita Calle Larios",
    date,
    time,
    timezone: BRUSSELS,
    partySize: 2
  });
}

describe("buildReservationIcs", () => {
  it("stores a winter Brussels start as restaurant-local time with TZID", () => {
    const content = ics("2026-12-14", "11:30");
    expect(content).toContain("DTSTART;TZID=Europe/Brussels:20261214T113000");
    expect(content).not.toContain("mesaro.com");
    expect(content).toContain("UID:RES-1@example.test");
    expect(content).toContain("DTEND;TZID=Europe/Brussels:20261214T130000");
    expect(content).not.toContain("DTSTART:20261214T103000Z");
    expect(content).not.toContain("DTSTART:20261214T123000Z");
  });

  it("stores a summer Brussels start in CEST wall time", () => {
    const content = ics("2026-07-14", "11:30");
    expect(content).toContain("DTSTART;TZID=Europe/Brussels:20260714T113000");
    expect(content).toContain("DTEND;TZID=Europe/Brussels:20260714T130000");
  });

  it("adds duration across the March spring-forward gap", () => {
    // 01:30 CET + 90 minutes is 04:00 CEST, because 02:00-03:00 does not exist.
    const content = ics("2026-03-29", "01:30");
    expect(content).toContain("DTSTART;TZID=Europe/Brussels:20260329T013000");
    expect(content).toContain("DTEND;TZID=Europe/Brussels:20260329T040000");
  });

  it("keeps the post-transition March time", () => {
    const content = ics("2026-03-29", "03:30");
    expect(content).toContain("DTSTART;TZID=Europe/Brussels:20260329T033000");
    expect(content).toContain("DTEND;TZID=Europe/Brussels:20260329T050000");
  });

  it("keeps the repeated October wall clock", () => {
    const content = ics("2026-10-25", "02:30");
    expect(content).toContain("DTSTART;TZID=Europe/Brussels:20261025T023000");
  });

  it("keeps a time that is the previous UTC date on the local calendar day", () => {
    const content = ics("2026-12-14", "00:30");
    expect(content).toContain("DTSTART;TZID=Europe/Brussels:20261214T003000");
    expect(content).not.toContain("20261213T233000");
  });

  it("keeps a summer midnight-crossing start on the local date", () => {
    const content = ics("2026-07-14", "00:30");
    expect(content).toContain("DTSTART;TZID=Europe/Brussels:20260714T003000");
    expect(content).not.toContain("20260713T223000");
  });
});
