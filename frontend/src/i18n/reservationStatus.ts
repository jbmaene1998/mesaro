import type { ReservationStatus } from "@/api/types";

import { messages, type SupportedLocale } from "@/i18n/messages";

const STATUS_KEYS = {
  CONFIRMED: "reservation.status.CONFIRMED",
  SEATED: "reservation.status.SEATED",
  COMPLETED: "reservation.status.COMPLETED",
  NO_SHOW: "reservation.status.NO_SHOW",
  CANCELLED: "reservation.status.CANCELLED"
} as const satisfies Record<ReservationStatus, keyof typeof messages.en>;

export function reservationStatusLabel(status: ReservationStatus, locale: SupportedLocale): string {
  const key = STATUS_KEYS[status];
  return messages[locale][key] ?? messages.en[key];
}
