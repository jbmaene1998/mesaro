package com.mesaro.email.layout;

import com.mesaro.email.ReservationEmailData;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;

/**
 * Builds plain-text and HTML bodies for guest reservation emails in the restaurant locale.
 */
public final class ReservationEmailComposer {

    private ReservationEmailComposer() {
    }

    public record ComposedEmail(String subject, String plainBody, EmailDocument document) {
    }

    public static ComposedEmail confirmation(ReservationEmailData data, String frontendUrl) {
        String locale = data.restaurantLocale();
        ZoneId zone = data.getTimezoneId();
        String date = GuestEmailMessages.formatDate(data.startAtUtc(), zone, locale);
        String time = GuestEmailMessages.formatTime(data.startAtUtc(), zone);
        String party = GuestEmailMessages.partySize(locale, data.partySize());
        String cancelUrl = buildCancelUrl(frontendUrl, data);
        String restaurant = safe(data.restaurantName());
        String guest = safe(data.guestName());
        String code = safe(data.confirmationCode());

        LinkedHashMap<String, String> rows = new LinkedHashMap<>();
        rows.put(GuestEmailMessages.text(locale, "label.confirmation"), code);
        rows.put(GuestEmailMessages.text(locale, "label.restaurant"), restaurant);
        rows.put(GuestEmailMessages.text(locale, "label.date"), date);
        rows.put(GuestEmailMessages.text(locale, "label.time"), time);
        rows.put(GuestEmailMessages.text(locale, "label.partySize"), party);

        String bodyHtml = EmailBlocks.paragraph(
                GuestEmailMessages.format(locale, "confirmation.greeting.html", EmailBlocks.escape(guest)))
                + EmailBlocks.detailRows(rows)
                + EmailBlocks.mutedNote(GuestEmailMessages.text(locale, "confirmation.arriveNote"))
                + (cancelUrl != null
                ? EmailBlocks.mutedNote(GuestEmailMessages.text(locale, "confirmation.cancelNote"))
                : "");

        StringBuilder plain = new StringBuilder();
        plain.append(GuestEmailMessages.format(locale, "confirmation.greeting.plain", guest)).append("\n\n");
        plain.append(GuestEmailMessages.text(locale, "confirmation.intro.plain")).append("\n\n");
        line(plain, GuestEmailMessages.text(locale, "label.confirmationCode"), code);
        line(plain, GuestEmailMessages.text(locale, "label.restaurant"), restaurant);
        line(plain, GuestEmailMessages.text(locale, "label.date"), date);
        line(plain, GuestEmailMessages.text(locale, "label.time"), time);
        line(plain, GuestEmailMessages.text(locale, "label.partySizePlain"), party);
        plain.append('\n').append(GuestEmailMessages.text(locale, "confirmation.arriveNote")).append("\n\n");
        if (cancelUrl != null) {
            plain.append(GuestEmailMessages.text(locale, "confirmation.cancelHeading")).append('\n');
            plain.append(cancelUrl).append("\n\n");
            plain.append(GuestEmailMessages.text(locale, "confirmation.cancelExpiry")).append("\n\n");
        }
        plain.append(GuestEmailMessages.text(locale, "confirmation.closing")).append("\n\n");
        plain.append(GuestEmailMessages.text(locale, "confirmation.signoff")).append('\n');
        plain.append(restaurant).append('\n');

        String cta = cancelUrl == null ? null : GuestEmailMessages.text(locale, "confirmation.cta");
        EmailDocument document = EmailDocument.guest(
                GuestEmailMessages.text(locale, "confirmation.title"),
                GuestEmailMessages.format(locale, "confirmation.preheader", restaurant),
                bodyHtml,
                cta,
                cancelUrl,
                GuestEmailMessages.htmlLanguage(locale)
        );
        return new ComposedEmail(
                GuestEmailMessages.format(locale, "confirmation.subject", restaurant, code),
                plain.toString(),
                document
        );
    }

    public static ComposedEmail reminder(String guestName,
                                         String restaurantName,
                                         String confirmationCode,
                                         int partySize,
                                         Instant startAtUtc,
                                         ZoneId timezone,
                                         String restaurantLocale) {
        String guest = safe(guestName);
        String restaurant = safe(restaurantName);
        String code = safe(confirmationCode);
        String date = GuestEmailMessages.formatDate(startAtUtc, timezone, restaurantLocale);
        String time = GuestEmailMessages.formatTime(startAtUtc, timezone);
        String when = GuestEmailMessages.formatDateAtTime(restaurantLocale, date, time)
                + " (" + timezone.getId() + ")";
        String party = GuestEmailMessages.partySize(restaurantLocale, partySize);

        LinkedHashMap<String, String> rows = new LinkedHashMap<>();
        rows.put(GuestEmailMessages.text(restaurantLocale, "label.confirmation"), code);
        rows.put(GuestEmailMessages.text(restaurantLocale, "label.restaurant"), restaurant);
        rows.put(GuestEmailMessages.text(restaurantLocale, "label.when"), when);
        rows.put(GuestEmailMessages.text(restaurantLocale, "label.partySize"), party);

        String bodyHtml = EmailBlocks.paragraph(
                GuestEmailMessages.format(restaurantLocale, "reminder.greeting.html", EmailBlocks.escape(guest)))
                + EmailBlocks.detailRows(rows)
                + EmailBlocks.mutedNote(GuestEmailMessages.text(restaurantLocale, "reminder.cancelNote"));

        StringBuilder plain = new StringBuilder();
        plain.append(GuestEmailMessages.format(restaurantLocale, "salutation.plain", guest)).append("\n\n");
        plain.append(GuestEmailMessages.format(restaurantLocale, "reminder.intro.plain", restaurant)).append("\n\n");
        line(plain, GuestEmailMessages.text(restaurantLocale, "label.confirmationCode"), code);
        line(plain, GuestEmailMessages.text(restaurantLocale, "label.partySizePlain"), party);
        line(plain, GuestEmailMessages.text(restaurantLocale, "label.when"), when);
        plain.append('\n').append(GuestEmailMessages.text(restaurantLocale, "reminder.cancelPlain")).append('\n');

        EmailDocument document = EmailDocument.guest(
                GuestEmailMessages.text(restaurantLocale, "reminder.title"),
                GuestEmailMessages.format(restaurantLocale, "reminder.preheader", restaurant),
                bodyHtml,
                null,
                null,
                GuestEmailMessages.htmlLanguage(restaurantLocale)
        );
        return new ComposedEmail(
                GuestEmailMessages.format(restaurantLocale, "reminder.subject", restaurant),
                plain.toString(),
                document
        );
    }

    public static ComposedEmail cancelled(String guestName,
                                          String restaurantName,
                                          String restaurantSlug,
                                          String confirmationCode,
                                          String cancelledBy,
                                          String restaurantLocale,
                                          String frontendUrl) {
        String guest = safe(guestName);
        String restaurant = safe(restaurantName);
        String code = safe(confirmationCode);
        String actor = GuestEmailMessages.cancelledBy(restaurantLocale, cancelledBy);
        String bookUrl = bookingPageUrl(frontendUrl, restaurantSlug);

        LinkedHashMap<String, String> rows = new LinkedHashMap<>();
        rows.put(GuestEmailMessages.text(restaurantLocale, "label.restaurant"), restaurant);
        rows.put(GuestEmailMessages.text(restaurantLocale, "label.confirmation"), code);
        rows.put(GuestEmailMessages.text(restaurantLocale, "cancelled.by.label"), actor);

        String bodyHtml = EmailBlocks.paragraph(
                GuestEmailMessages.format(restaurantLocale, "cancelled.greeting.html", EmailBlocks.escape(guest)))
                + EmailBlocks.detailRows(rows);

        StringBuilder plain = new StringBuilder();
        plain.append(GuestEmailMessages.format(restaurantLocale, "salutation.plain", guest)).append("\n\n");
        plain.append(GuestEmailMessages.format(restaurantLocale, "cancelled.intro.plain", restaurant)).append('\n');
        line(plain, GuestEmailMessages.text(restaurantLocale, "cancelled.confirmationLabel"), code);
        line(plain, GuestEmailMessages.text(restaurantLocale, "cancelled.by.label"), actor);
        plain.append('\n').append(GuestEmailMessages.text(restaurantLocale, "cancelled.bookAgain"))
                .append(' ').append(bookUrl).append('\n');

        EmailDocument document = EmailDocument.guest(
                GuestEmailMessages.text(restaurantLocale, "cancelled.title"),
                GuestEmailMessages.text(restaurantLocale, "cancelled.preheader"),
                bodyHtml,
                GuestEmailMessages.text(restaurantLocale, "cancelled.cta"),
                bookUrl,
                GuestEmailMessages.htmlLanguage(restaurantLocale)
        );
        return new ComposedEmail(
                GuestEmailMessages.text(restaurantLocale, "cancelled.subject"),
                plain.toString(),
                document
        );
    }

    public static ComposedEmail updated(String guestName,
                                        String restaurantName,
                                        String restaurantSlug,
                                        String confirmationCode,
                                        String restaurantLocale,
                                        String frontendUrl) {
        String guest = safe(guestName);
        String restaurant = safe(restaurantName);
        String code = safe(confirmationCode);
        String bookUrl = bookingPageUrl(frontendUrl, restaurantSlug);

        LinkedHashMap<String, String> rows = new LinkedHashMap<>();
        rows.put(GuestEmailMessages.text(restaurantLocale, "label.restaurant"), restaurant);
        rows.put(GuestEmailMessages.text(restaurantLocale, "label.confirmation"), code);

        String bodyHtml = EmailBlocks.paragraph(
                GuestEmailMessages.format(
                        restaurantLocale,
                        "updated.greeting.html",
                        EmailBlocks.escape(guest),
                        EmailBlocks.escape(restaurant)))
                + EmailBlocks.detailRows(rows);

        StringBuilder plain = new StringBuilder();
        plain.append(GuestEmailMessages.format(restaurantLocale, "salutation.plain", guest)).append("\n\n");
        plain.append(GuestEmailMessages.format(restaurantLocale, "updated.intro.plain", restaurant)).append('\n');
        line(plain, GuestEmailMessages.text(restaurantLocale, "updated.confirmationLabel"), code);
        plain.append('\n').append(GuestEmailMessages.text(restaurantLocale, "updated.viewDetails"))
                .append(' ').append(bookUrl).append('\n');

        EmailDocument document = EmailDocument.guest(
                GuestEmailMessages.text(restaurantLocale, "updated.title"),
                GuestEmailMessages.text(restaurantLocale, "updated.preheader"),
                bodyHtml,
                GuestEmailMessages.text(restaurantLocale, "updated.cta"),
                bookUrl,
                GuestEmailMessages.htmlLanguage(restaurantLocale)
        );
        return new ComposedEmail(
                GuestEmailMessages.text(restaurantLocale, "updated.subject"),
                plain.toString(),
                document
        );
    }

    public static String bookingPageUrl(String frontendUrl, String restaurantSlug) {
        String base = EmailLayout.trimTrailingSlash(frontendUrl);
        if (restaurantSlug == null || restaurantSlug.isBlank()) {
            return base;
        }
        return base + "/r/" + restaurantSlug.trim();
    }

    private static void line(StringBuilder plain, String label, String value) {
        plain.append(label).append(": ").append(value).append('\n');
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static String buildCancelUrl(String frontendUrl, ReservationEmailData data) {
        String cancelToken = data.cancelToken();
        if (cancelToken == null || cancelToken.isEmpty()) {
            return null;
        }
        String base = EmailLayout.trimTrailingSlash(frontendUrl);
        String slug = data.restaurantSlug() == null ? "" : data.restaurantSlug().trim();
        String code = data.confirmationCode();
        String path = slug.isEmpty()
                ? base + "/r/_/reservation/" + code
                : base + "/r/" + slug + "/reservation/" + code;
        return path + "?cancelToken=" + URLEncoder.encode(cancelToken, StandardCharsets.UTF_8);
    }
}
