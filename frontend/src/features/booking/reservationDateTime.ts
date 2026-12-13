import { formatInTimeZone } from "date-fns-tz";
import type { Locale } from "date-fns";
import { enUS, es, fr, nl } from "date-fns/locale";

import type { SupportedLocale } from "@/i18n";
import { zonedWallTimeToUtc } from "@/features/booking/zonedWallTime";

const DATE_FNS_LOCALES: Record<SupportedLocale, Locale> = {
  en: enUS,
  nl,
  fr,
  es
};

export interface GuestReservationDateTime {
  date: string;
  time: string;
  timezone: string;
  locale?: SupportedLocale;
}

/**
 * Format a guest reservation whose `date` and `time` are already wall-clock
 * values in the restaurant timezone.
 *
 * Parsing those fields with `new Date("yyyy-MM-ddTHH:mm:ss")` treats them as
 * the browser's zone. Formatting that instant again in the restaurant zone
 * applies the offset a second time (11:30 in Brussels became 12:30).
 */
export function formatGuestReservationDateTime(reservation: GuestReservationDateTime): string {
  const zone = reservation.timezone?.trim() || "UTC";
  const locale = DATE_FNS_LOCALES[reservation.locale ?? "en"] ?? enUS;

  try {
    const instant = zonedWallTimeToUtc(reservation.date, reservation.time, zone);
    if (Number.isNaN(instant.getTime())) {
      return `${reservation.date} ${reservation.time}`;
    }
    return formatInTimeZone(instant, zone, "PPP p zzz", { locale });
  } catch {
    return `${reservation.date} ${reservation.time}`;
  }
}
