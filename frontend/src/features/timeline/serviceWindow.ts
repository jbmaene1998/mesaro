/** Minutes from midnight for the earliest shift start, or null when there is no service window. */
export function earliestServiceStartMinutes(shifts: { startTime: string }[]): number | null {
  let earliest: number | null = null;
  for (const shift of shifts) {
    const match = /^(\d{1,2}):(\d{2})/.exec(shift.startTime.trim());
    if (!match) {
      continue;
    }
    const minutes = Number(match[1]) * 60 + Number(match[2]);
    if (!Number.isFinite(minutes)) {
      continue;
    }
    if (earliest === null || minutes < earliest) {
      earliest = minutes;
    }
  }
  return earliest;
}

export function scrollLeftForServiceStart(
  startMinutes: number,
  slotMinutes: number,
  cellWidth: number,
  leftColumnWidth: number
): number {
  if (slotMinutes <= 0) {
    return 0;
  }
  return Math.max(leftColumnWidth + (startMinutes / slotMinutes) * cellWidth - 24, 0);
}
