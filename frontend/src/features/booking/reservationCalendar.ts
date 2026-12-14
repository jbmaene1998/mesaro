import { formatInTimeZone } from "date-fns-tz";

import { zonedWallTimeToUtc } from "@/features/booking/zonedWallTime";
import { PRODUCT_NAME, senderDomain } from "@/lib/publicSite";

const DEFAULT_DURATION_MS = 90 * 60 * 1000;

export interface ReservationCalendarInput {
  confirmationCode: string;
  restaurantName: string;
  date: string;
  time: string;
  timezone?: string;
  partySize: number | undefined;
}

/**
 * ICS for a guest confirmation. Start and end use the restaurant timezone id
 * so the wall clock stays 11:30 in Europe/Brussels even when the browser zone
 * is UTC. Stamping a browser-local `format()` result with `Z` labels the wrong
 * instant as UTC.
 */
export function buildReservationIcs(input: ReservationCalendarInput): string {
  const zone = input.timezone?.trim() || "UTC";
  const start = resolveCalendarStart(input.date, input.time, zone);
  const end = new Date(start.getTime() + DEFAULT_DURATION_MS);
  const dtStamp = formatInTimeZone(new Date(), "UTC", "yyyyMMdd'T'HHmmss'Z'");
  const dtStart = formatInTimeZone(start, zone, "yyyyMMdd'T'HHmmss");
  const dtEnd = formatInTimeZone(end, zone, "yyyyMMdd'T'HHmmss");

  return [
    "BEGIN:VCALENDAR",
    "VERSION:2.0",
    `PRODID:-//${PRODUCT_NAME}//Reservation//EN`,
    "BEGIN:VEVENT",
    `UID:${input.confirmationCode}@${senderDomain()}`,
    `DTSTAMP:${dtStamp}`,
    `DTSTART;TZID=${zone}:${dtStart}`,
    `DTEND;TZID=${zone}:${dtEnd}`,
    `SUMMARY:${input.restaurantName} Reservation`,
    `DESCRIPTION:Confirmation ${input.confirmationCode}${input.partySize ? `, Party Size ${input.partySize}` : ""}`,
    "END:VEVENT",
    "END:VCALENDAR"
  ].join("\r\n");
}

function resolveCalendarStart(date: string, time: string, timezone: string) {
  const instant = zonedWallTimeToUtc(date, time, timezone);
  if (Number.isNaN(instant.getTime())) {
    return new Date(`${date}T${time}`);
  }
  return instant;
}
