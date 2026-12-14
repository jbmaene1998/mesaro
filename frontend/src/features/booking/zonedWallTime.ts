import { toLocalDateTime } from "@/lib/date";

/**
 * Convert a restaurant wall-clock time to a UTC instant without reading the
 * browser timezone.
 *
 * `date-fns-tz` `fromZonedTime` reads local date parts while resolving an
 * overlap, so the same 02:30 on a fall-back day became GMT+1 on a UTC host
 * and GMT+2 on an America/New_York host. When both offsets are valid, this
 * keeps the earlier instant (the first time the clock shows that minute).
 */
export function zonedWallTimeToUtc(date: string, time: string, timeZone: string): Date {
  const wallClock = toLocalDateTime(date, time);
  const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})$/.exec(wallClock);
  if (!match || !timeZone) {
    return new Date(NaN);
  }

  const year = Number(match[1]);
  const month = Number(match[2]);
  const day = Number(match[3]);
  const hour = Number(match[4]);
  const minute = Number(match[5]);
  const second = Number(match[6]);
  const desired = {
    year: match[1],
    month: match[2],
    day: match[3],
    hour: match[4],
    minute: match[5],
    second: match[6]
  };
  const utcGuess = Date.UTC(year, month - 1, day, hour, minute, second);
  const matches: number[] = [];

  for (let offsetMinutes = -14 * 60; offsetMinutes <= 14 * 60; offsetMinutes += 15) {
    const utcMs = utcGuess - offsetMinutes * 60_000;
    if (sameWallClock(utcMs, timeZone, desired)) {
      matches.push(utcMs);
    }
  }

  if (matches.length === 0) {
    return new Date(utcGuess);
  }

  matches.sort((left, right) => left - right);
  return new Date(matches[0]);
}

function sameWallClock(
  utcMs: number,
  timeZone: string,
  desired: { year: string; month: string; day: string; hour: string; minute: string; second: string }
) {
  let parts: Intl.DateTimeFormatPart[];
  try {
    parts = new Intl.DateTimeFormat("en-US", {
      timeZone,
      hourCycle: "h23",
      year: "numeric",
      month: "2-digit",
      day: "2-digit",
      hour: "2-digit",
      minute: "2-digit",
      second: "2-digit"
    }).formatToParts(new Date(utcMs));
  } catch {
    return false;
  }

  const value = (type: Intl.DateTimeFormatPartTypes) => parts.find((part) => part.type === type)?.value ?? "";
  const hour = value("hour") === "24" ? "00" : value("hour");
  return (
    value("year") === desired.year &&
    value("month") === desired.month &&
    value("day") === desired.day &&
    hour === desired.hour &&
    value("minute") === desired.minute &&
    value("second") === desired.second
  );
}
