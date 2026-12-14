package com.mesaro.email;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

/**
 * Data required to send a reservation confirmation email.
 */
public record ReservationEmailData(
        String confirmationCode,
        String guestName,
        String guestEmail,
        int partySize,
        Instant startAtUtc,
        Instant endAtUtc,
        String timezone,
        String restaurantName,
        String restaurantSlug,
        List<String> tableLabels,
        String cancelToken,
        /**
         * Restaurant locale at booking time ({@code fr}, {@code nl}, {@code en}, {@code es},
         * or a regional tag such as {@code fr-BE}). Null on outbox events queued before this
         * field existed; those confirmation emails stay in English.
         */
        String restaurantLocale
) {
    public ZoneId getTimezoneId() {
        return ZoneId.of(timezone);
    }
}
