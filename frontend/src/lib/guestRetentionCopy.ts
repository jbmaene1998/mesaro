import type { SupportedLocale } from "@/i18n";

/**
 * Guest personal data on finished reservations is anonymised by
 * GdprRetentionService after app.gdpr.reservation-pii-retention-days (365).
 * The job replaces name, email, phone, and notes. It does not delete the row.
 */
export const GUEST_RETENTION_SUMMARY: Record<SupportedLocale, string> = {
  en: "Guest data is anonymised after 365 days. Name, email, phone, and notes on past reservations are cleared so the guest can no longer be identified. Email and audit logs are kept for up to 90 days.",
  nl: "Gastgegevens worden na 365 dagen geanonimiseerd. Naam, e-mail, telefoon en notities van eerdere reserveringen worden gewist, zodat de gast niet meer te identificeren is. E-mail- en auditlogs worden maximaal 90 dagen bewaard.",
  fr: "Les données clients sont anonymisées après 365 jours. Le nom, l'e-mail, le téléphone et les notes des réservations passées sont effacés afin que le client ne soit plus identifiable. Les journaux d'e-mail et d'audit sont conservés au plus 90 jours.",
  es: "Los datos de los clientes se anonimizan después de 365 días. El nombre, el email, el teléfono y las notas de reservas pasadas se borran para que el cliente ya no sea identificable. Los registros de email y auditoría se conservan como máximo 90 días."
};

/** Subscription cancel does not delete account or restaurant rows. Account deletion does. */
export const CANCELLATION_SUMMARY: Record<SupportedLocale, string> = {
  en: "Cancelling the subscription does not delete your account or your restaurants. The subscription is marked canceled and the restaurant quota returns to 1. Restaurant and reservation records stay. If you delete the account, it is anonymised immediately, restaurants you own stop taking bookings, and those restaurants are removed after 7 days.",
  nl: "Opzeggen van het abonnement verwijdert je account of je restaurants niet. Het abonnement wordt als geannuleerd gemarkeerd en het restaurantquotum gaat terug naar 1. Restaurant- en reserveringsgegevens blijven staan. Als je het account verwijdert, wordt het meteen geanonimiseerd, stoppen restaurants waarvan je eigenaar bent met boekingen, en worden die restaurants na 7 dagen verwijderd.",
  fr: "Résilier l'abonnement ne supprime pas votre compte ni vos restaurants. L'abonnement est marqué comme annulé et le quota de restaurants revient à 1. Les données du restaurant et des réservations restent. Si vous supprimez le compte, il est anonymisé immédiatement, les restaurants que vous possédez n'acceptent plus de réservations, et ils sont supprimés après 7 jours.",
  es: "Cancelar la suscripción no elimina tu cuenta ni tus restaurantes. La suscripción queda marcada como cancelada y el cupo de restaurantes vuelve a 1. Los datos del restaurante y de las reservas se conservan. Si eliminas la cuenta, se anonimiza de inmediato, los restaurantes de tu propiedad dejan de aceptar reservas y se eliminan después de 7 días."
};

export const GUEST_RETENTION_PRIVACY: Record<SupportedLocale, string[]> = {
  en: [
    "Guest reservation data (name, email, phone, and notes) is anonymised 365 days after the reservation ends. Notes are cleared.",
    "Anonymised reservations stay on record without that personal data.",
    "Email and audit logs are kept for up to 90 days."
  ],
  nl: [
    "Persoonsgegevens van gastreserveringen (naam, e-mail, telefoon en notities) worden 365 dagen na het einde van de reservering geanonimiseerd. Notities worden gewist.",
    "Geanonimiseerde reserveringen blijven bewaard zonder die persoonsgegevens.",
    "E-mail- en auditlogs worden maximaal 90 dagen bewaard."
  ],
  fr: [
    "Les données personnelles des réservations (nom, e-mail, téléphone et notes) sont anonymisées 365 jours après la fin de la réservation. Les notes sont effacées.",
    "Les réservations anonymisées restent enregistrées sans ces données personnelles.",
    "Les journaux d'e-mail et d'audit sont conservés au plus 90 jours."
  ],
  es: [
    "Los datos personales de las reservas (nombre, email, teléfono y notas) se anonimizan 365 días después de que termina la reserva. Las notas se borran.",
    "Las reservas anonimizadas permanecen registradas sin esos datos personales.",
    "Los registros de email y auditoría se conservan como máximo 90 días."
  ]
};
