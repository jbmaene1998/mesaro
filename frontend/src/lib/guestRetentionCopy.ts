import type { SupportedLocale } from "@/i18n";

/**
 * Guest personal data on finished reservations is anonymised by
 * GdprRetentionService after app.gdpr.reservation-pii-retention-days (365).
 * The job replaces name, email, phone, and notes. It does not delete the row.
 */
export const GUEST_RETENTION_SUMMARY: Record<SupportedLocale, string> = {
  en: "Guest data is anonymised after 365 days. Name, email, phone, and notes on past reservations are replaced so the guest can no longer be identified.",
  nl: "Gastgegevens worden na 365 dagen geanonimiseerd. Naam, e-mail, telefoon en notities van eerdere reserveringen worden vervangen, zodat de gast niet meer te identificeren is.",
  fr: "Les données clients sont anonymisées après 365 jours. Le nom, l'e-mail, le téléphone et les notes des réservations passées sont remplacés afin que le client ne soit plus identifiable.",
  es: "Los datos de los clientes se anonimizan después de 365 días. El nombre, el email, el teléfono y las notas de reservas pasadas se sustituyen para que el cliente ya no sea identificable."
};

export const GUEST_RETENTION_PRIVACY: Record<SupportedLocale, string[]> = {
  en: [
    "Guest reservation data (name, email, phone, and notes) is anonymised 365 days after the reservation ends.",
    "Anonymised reservations stay on record without that personal data."
  ],
  nl: [
    "Persoonsgegevens van gastreserveringen (naam, e-mail, telefoon en notities) worden 365 dagen na het einde van de reservering geanonimiseerd.",
    "Geanonimiseerde reserveringen blijven bewaard zonder die persoonsgegevens."
  ],
  fr: [
    "Les données personnelles des réservations (nom, e-mail, téléphone et notes) sont anonymisées 365 jours après la fin de la réservation.",
    "Les réservations anonymisées restent enregistrées sans ces données personnelles."
  ],
  es: [
    "Los datos personales de las reservas (nombre, email, teléfono y notas) se anonimizan 365 días después de que termina la reserva.",
    "Las reservas anonimizadas permanecen registradas sin esos datos personales."
  ]
};
