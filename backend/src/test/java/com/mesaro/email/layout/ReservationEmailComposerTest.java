package com.mesaro.email.layout;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.mesaro.email.ReservationEmailData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReservationEmailComposerTest {

    private static final Instant EVENING = Instant.parse("2026-01-15T18:00:00Z");
    private static final Instant AFTER_MIDNIGHT = Instant.parse("2026-01-15T23:30:00Z");
    private static final ZoneId BRUSSELS = ZoneId.of("Europe/Brussels");

    @Test
    void confirmation_buildsStructuredHtmlWithCancelCtaAndPlainTextFallback() {
        ReservationEmailData data = new ReservationEmailData(
                "RES-2026-ABCD1234",
                "Guest <Name>",
                "guest@example.com",
                2,
                Instant.parse("2026-01-15T18:00:00Z"),
                Instant.parse("2026-01-15T19:30:00Z"),
                "UTC",
                "Demo Bistro",
                "demo-restaurant",
                List.of("T1"),
                "cancel-token",
                null
        );

        var composed = ReservationEmailComposer.confirmation(data, "http://localhost:3000");
        EmailLayout layout = new EmailLayout("http://localhost:3000", "support@mesaro.com");
        String html = layout.render(composed.document());

        assertThat(composed.subject()).contains("RES-2026-ABCD1234");
        assertThat(composed.plainBody()).contains("cancelToken=cancel-token");
        assertThat(composed.plainBody()).contains("Confirmation Code: RES-2026-ABCD1234");
        assertThat(composed.plainBody()).contains("Thursday, January 15, 2026");
        assertThat(composed.plainBody()).contains("18:00");
        assertThat(composed.plainBody()).doesNotContain("PM").doesNotContain("AM").doesNotContain("6:00");
        assertThat(composed.document().ctaLabel()).isEqualTo("Cancel reservation");
        assertThat(composed.document().ctaUrl()).contains("/r/demo-restaurant/reservation/RES-2026-ABCD1234");
        assertThat(composed.document().ctaUrl()).contains("cancelToken=cancel-token");
        assertThat(composed.document().language()).isEqualTo("en");
        assertThat(html).contains("role=\"presentation\"");
        assertThat(html).contains("lang=\"en\"");
        assertThat(html).contains("Guest &lt;Name&gt;");
        assertThat(html).contains("Demo Bistro");
        assertThat(html).contains("Cancel reservation");
        assertThat(html).contains("Sent by Mesaro");
        assertThat(html).doesNotContain("-------------------");
    }

    @Test
    void confirmation_usesRestaurantWallClockAcrossWinterSummerAndDst() {
        assertConfirmationClock("2026-12-14T10:30:00Z", "Monday, December 14, 2026", "11:30");
        assertConfirmationClock("2026-07-14T09:30:00Z", "Tuesday, July 14, 2026", "11:30");
        assertConfirmationClock("2026-03-29T00:30:00Z", "Sunday, March 29, 2026", "01:30");
        assertConfirmationClock("2026-03-29T01:30:00Z", "Sunday, March 29, 2026", "03:30");
        assertConfirmationClock("2026-10-25T00:30:00Z", "Sunday, October 25, 2026", "02:30");
        assertConfirmationClock("2026-10-25T01:30:00Z", "Sunday, October 25, 2026", "02:30");
        // 00:30 in Brussels is still the previous UTC date.
        assertConfirmationClock("2026-12-13T23:30:00Z", "Monday, December 14, 2026", "00:30");
        assertConfirmationClock("2026-07-13T22:30:00Z", "Tuesday, July 14, 2026", "00:30");
        assertConfirmationClock("2026-10-24T22:30:00Z", "Sunday, October 25, 2026", "00:30");
    }

    @Test
    void reminder_usesRestaurantWallClockAcrossWinterSummerAndDst() {
        assertReminderClock("2026-12-14T10:30:00Z", "Monday, December 14, 2026 at 11:30");
        assertReminderClock("2026-07-14T09:30:00Z", "Tuesday, July 14, 2026 at 11:30");
        assertReminderClock("2026-03-29T00:30:00Z", "Sunday, March 29, 2026 at 01:30");
        assertReminderClock("2026-03-29T01:30:00Z", "Sunday, March 29, 2026 at 03:30");
        assertReminderClock("2026-10-25T00:30:00Z", "Sunday, October 25, 2026 at 02:30");
        assertReminderClock("2026-12-13T23:30:00Z", "Monday, December 14, 2026 at 00:30");
        assertReminderClock("2026-07-13T22:30:00Z", "Tuesday, July 14, 2026 at 00:30");
    }

    private static void assertConfirmationClock(String startUtc, String date, String time) {
        ReservationEmailData data = brusselsEmail(Instant.parse(startUtc));
        var composed = ReservationEmailComposer.confirmation(data, "http://localhost:3000");
        assertThat(composed.plainBody()).contains("Date: " + date);
        assertThat(composed.plainBody()).contains("Time: " + time);
        assertThat(composed.document().bodyHtml()).contains(date);
        assertThat(composed.document().bodyHtml()).contains(time);
        assertThat(composed.document().ctaUrl())
                .contains("/r/demo-restaurant/reservation/RES-TZ");
    }

    private static void assertReminderClock(String startUtc, String expected) {
        var composed = ReservationEmailComposer.reminder(
                "Ada",
                "Demo Bistro",
                "RES-TZ",
                2,
                Instant.parse(startUtc),
                ZoneId.of("Europe/Brussels"),
                "en"
        );
        assertThat(composed.plainBody()).contains(expected);
        assertThat(composed.plainBody()).doesNotContain("AM").doesNotContain("PM");
    }

    private static ReservationEmailData brusselsEmail(Instant startAtUtc) {
        return new ReservationEmailData(
                "RES-TZ",
                "Ada",
                "ada@example.com",
                2,
                startAtUtc,
                startAtUtc.plusSeconds(90 * 60),
                "Europe/Brussels",
                "Bonita Calle Larios",
                "demo-restaurant",
                List.of("T1"),
                "cancel-token",
                null
        );
    }

    @Test
    void reminder_buildsDetailRowsWithoutCta() {
        var composed = ReservationEmailComposer.reminder(
                "Ada",
                "Demo Bistro",
                "RES-1",
                4,
                EVENING,
                BRUSSELS,
                "en"
        );

        assertThat(composed.document().ctaUrl()).isNull();
        assertThat(composed.document().bodyHtml()).contains("Confirmation");
        assertThat(composed.plainBody()).contains("RES-1");
        assertThat(composed.plainBody()).contains("cancellation link");
        assertThat(composed.plainBody()).contains("19:00");
        assertThat(composed.plainBody()).contains("Thursday, January 15, 2026 at 19:00");
        assertThat(composed.plainBody()).doesNotContain("PM").doesNotContain("7:00");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "en|en|Reservation Confirmed|Thursday, January 15, 2026|19:00|Cancel reservation|Confirmation Code|2 guests",
            "en-GB|en-GB|Reservation Confirmed|Thursday, 15 January 2026|19:00|Cancel reservation|Confirmation Code|2 guests",
            "en-US|en-US|Reservation Confirmed|Thursday, January 15, 2026|19:00|Cancel reservation|Confirmation Code|2 guests",
            "fr|fr|Réservation confirmée|jeudi 15 janvier 2026|19:00|Annuler la réservation|Code de confirmation|2 personnes",
            "fr-BE|fr-BE|Réservation confirmée|jeudi 15 janvier 2026|19:00|Annuler la réservation|Code de confirmation|2 personnes",
            "nl|nl|Reservering bevestigd|donderdag 15 januari 2026|19:00|Reservering annuleren|Bevestigingscode|2 personen",
            "nl-BE|nl-BE|Reservering bevestigd|donderdag 15 januari 2026|19:00|Reservering annuleren|Bevestigingscode|2 personen",
            "es|es|Reserva confirmada|jueves, 15 de enero de 2026|19:00|Cancelar la reserva|Código de confirmación|2 personas",
            "es-ES|es-ES|Reserva confirmada|jueves, 15 de enero de 2026|19:00|Cancelar la reserva|Código de confirmación|2 personas",
            "de-DE|en|Reservation Confirmed|Thursday, January 15, 2026|19:00|Cancel reservation|Confirmation Code|2 guests",
            "pt-PT|en|Reservation Confirmed|Thursday, January 15, 2026|19:00|Cancel reservation|Confirmation Code|2 guests"
    })
    void confirmation_rendersRestaurantLocaleWithLocalDateAnd24HourTime(String locale,
                                                                        String htmlLang,
                                                                        String subject,
                                                                        String date,
                                                                        String time,
                                                                        String cta,
                                                                        String codeLabel,
                                                                        String party) {
        var composed = ReservationEmailComposer.confirmation(sample(locale, 2, EVENING), "http://localhost:3000");
        String html = new EmailLayout("http://localhost:3000", "support@mesaro.com")
                .render(composed.document());

        assertThat(composed.subject()).startsWith(subject);
        assertThat(composed.subject()).contains("RES-2026-ABCD1234");
        assertThat(composed.document().language()).isEqualTo(htmlLang);
        assertThat(composed.document().ctaLabel()).isEqualTo(cta);
        assertThat(composed.plainBody()).contains(date);
        assertThat(composed.plainBody()).contains(time);
        assertThat(composed.plainBody()).contains(codeLabel + ": RES-2026-ABCD1234");
        assertThat(composed.plainBody()).contains(party);
        assertThat(composed.plainBody()).doesNotContain("PM").doesNotContain("AM").doesNotContain("7:00");
        assertThat(html).contains("lang=\"" + htmlLang + "\"");
        assertThat(html).contains(date);
        assertThat(html).contains(time);
        assertThat(html).contains(cta);
        assertThat(html).doesNotContain("PM").doesNotContain("7:00");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "english", "xx", "ca", "EN"})
    void confirmation_unknownLocaleFallsBackToEnglish(String locale) {
        var composed = ReservationEmailComposer.confirmation(sample(locale, 2, EVENING), "http://localhost:3000");

        assertThat(composed.subject()).startsWith("Reservation Confirmed");
        assertThat(composed.document().language()).isEqualTo("en");
        assertThat(composed.plainBody()).contains("Thursday, January 15, 2026");
        assertThat(composed.plainBody()).contains("19:00");
        assertThat(composed.plainBody()).doesNotContain("PM");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "en|1 guest|1 guests",
            "fr|1 personne|1 personnes",
            "nl|1 persoon|1 personen",
            "es|1 persona|1 personas"
    })
    void confirmation_usesSingularPartySize(String locale, String expected, String plural) {
        var composed = ReservationEmailComposer.confirmation(sample(locale, 1, EVENING), "http://localhost:3000");

        assertThat(composed.plainBody()).contains(expected);
        assertThat(composed.plainBody()).doesNotContain(plural);
        assertThat(composed.document().bodyHtml()).contains(expected);
        assertThat(composed.document().bodyHtml()).doesNotContain(plural);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "en|Reminder: your reservation at Demo Bistro|Thursday, January 15, 2026 at 19:00|cancellation link",
            "fr|Rappel : votre réservation chez Demo Bistro|jeudi 15 janvier 2026 à 19:00|lien d'annulation",
            "nl|Herinnering: uw reservering bij Demo Bistro|donderdag 15 januari 2026 om 19:00|annuleringslink",
            "es|Recordatorio: su reserva en Demo Bistro|jueves, 15 de enero de 2026 a las 19:00|enlace de cancelación"
    })
    void reminder_rendersLocaleAnd24HourTime(String locale, String subject, String when, String cancelPhrase) {
        var composed = ReservationEmailComposer.reminder(
                "Ada", "Demo Bistro", "RES-1", 4, EVENING, BRUSSELS, locale);

        assertThat(composed.subject()).isEqualTo(subject);
        assertThat(composed.plainBody()).contains(when);
        assertThat(composed.plainBody()).contains("(Europe/Brussels)");
        assertThat(composed.plainBody()).contains(cancelPhrase);
        assertThat(composed.plainBody()).contains("19:00");
        assertThat(composed.plainBody()).doesNotContain("PM").doesNotContain("7:00");
        assertThat(composed.document().language()).isEqualTo(locale);
        assertThat(composed.document().ctaUrl()).isNull();
    }

    @Test
    void confirmation_formatsTimesAfterMidnightIn24HourClock() {
        for (String locale : List.of("en", "fr", "nl", "es")) {
            var composed = ReservationEmailComposer.confirmation(sample(locale, 2, AFTER_MIDNIGHT), "http://localhost:3000");
            assertThat(composed.plainBody()).contains("00:30");
            assertThat(composed.plainBody()).doesNotContain("12:30");
            assertThat(composed.plainBody()).doesNotContain("AM").doesNotContain("PM");
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "en|Your reservation was cancelled|Guest|Book again",
            "fr|Votre réservation a été annulée|Le client|Réserver à nouveau",
            "nl|Uw reservering is geannuleerd|De gast|Opnieuw reserveren",
            "es|Su reserva ha sido cancelada|El cliente|Reservar de nuevo",
            "it-IT|Your reservation was cancelled|Guest|Book again"
    })
    void cancelled_rendersLocale(String locale, String subject, String actor, String cta) {
        var composed = ReservationEmailComposer.cancelled(
                "Ada", "Demo Bistro", "demo-restaurant", "RES-1", "GUEST", locale, "http://localhost:3000");

        assertThat(composed.subject()).isEqualTo(subject);
        assertThat(composed.plainBody()).contains(actor);
        assertThat(composed.plainBody()).contains("http://localhost:3000/r/demo-restaurant");
        assertThat(composed.document().ctaLabel()).isEqualTo(cta);
        assertThat(composed.document().bodyHtml()).contains(actor);
    }

    @Test
    void cancelled_translatesRestaurantAndClosureActorsAndKeepsUnknownCodes() {
        var closure = ReservationEmailComposer.cancelled(
                "Ada", "Demo Bistro", "demo", "RES-1", "RESTAURANT_CLOSURE", "es", "http://localhost:3000");
        var staff = ReservationEmailComposer.cancelled(
                "Ada", "Demo Bistro", "demo", "RES-1", "ADMIN", "nl", "http://localhost:3000");
        var unknown = ReservationEmailComposer.cancelled(
                "Ada", "Demo Bistro", "demo", "RES-1", "STAFF", "fr", "http://localhost:3000");

        assertThat(closure.plainBody()).contains("Cierre del restaurante");
        assertThat(staff.plainBody()).contains("Het restaurant");
        assertThat(unknown.plainBody()).contains("STAFF");
        assertThat(unknown.plainBody()).doesNotContain("Le client");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "en|Your reservation was updated|View restaurant",
            "fr|Votre réservation a été modifiée|Voir le restaurant",
            "nl|Uw reservering is gewijzigd|Restaurant bekijken",
            "es|Su reserva ha sido modificada|Ver el restaurante",
            "de|Your reservation was updated|View restaurant"
    })
    void updated_rendersLocale(String locale, String subject, String cta) {
        var composed = ReservationEmailComposer.updated(
                "Ada <Guest>", "Demo Bistro", "demo-restaurant", "RES-9", locale, "http://localhost:3000");
        String html = new EmailLayout("http://localhost:3000", null).render(composed.document());

        assertThat(composed.subject()).isEqualTo(subject);
        assertThat(composed.document().ctaLabel()).isEqualTo(cta);
        assertThat(composed.plainBody()).contains("RES-9");
        assertThat(composed.plainBody()).contains("http://localhost:3000/r/demo-restaurant");
        assertThat(html).contains("Ada &lt;Guest&gt;");
        assertThat(html).contains(cta);
    }

    @Test
    void bundles_useTheSameKeysInEveryLanguage() {
        var english = GuestEmailMessages.bundleKeys("en");
        assertThat(english).isNotEmpty();
        assertThat(GuestEmailMessages.bundleKeys("fr")).isEqualTo(english);
        assertThat(GuestEmailMessages.bundleKeys("nl")).isEqualTo(english);
        assertThat(GuestEmailMessages.bundleKeys("es")).isEqualTo(english);
    }

    @Test
    void icsDescription_keepsEnglishBackslashNForTwoGuests() {
        assertThat(GuestEmailMessages.format(
                "en",
                "ics.description",
                GuestEmailMessages.partySize("en", 2),
                "RES-2026-ABCD1234"
        )).isEqualTo("Reservation for 2 guests\\nConfirmation: RES-2026-ABCD1234");
        assertThat(GuestEmailMessages.format("fr", "ics.summary", "Demo Bistro"))
                .isEqualTo("Réservation chez Demo Bistro");
        assertThat(GuestEmailMessages.format(
                "es",
                "ics.description",
                GuestEmailMessages.partySize("es", 1),
                "RES-1"
        )).isEqualTo("Reserva para 1 persona\\nConfirmación: RES-1");
    }

    @Test
    void legacyOutboxPayloadWithoutLocale_rendersEnglishConfirmation() throws Exception {
        String json = """
                {
                  "confirmationCode": "RES-1",
                  "guestName": "Ada",
                  "guestEmail": "ada@example.com",
                  "partySize": 2,
                  "startAtUtc": "2026-01-15T18:00:00Z",
                  "endAtUtc": "2026-01-15T19:30:00Z",
                  "timezone": "Europe/Brussels",
                  "restaurantName": "Demo Bistro",
                  "restaurantSlug": "demo",
                  "tableLabels": ["T1"],
                  "cancelToken": "tok"
                }
                """;
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        ReservationEmailData data = mapper.readValue(json, ReservationEmailData.class);

        assertThat(data.restaurantLocale()).isNull();
        var composed = ReservationEmailComposer.confirmation(data, "http://localhost:3000");
        assertThat(composed.subject()).startsWith("Reservation Confirmed");
        assertThat(composed.plainBody()).contains("19:00");
        assertThat(composed.plainBody()).contains("Thursday, January 15, 2026");
        assertThat(composed.plainBody()).doesNotContain("PM");
    }

    @Test
    void bookingPageUrl_usesSlugWhenPresent() {
        assertThat(ReservationEmailComposer.bookingPageUrl("http://localhost:3000", "demo-restaurant"))
                .isEqualTo("http://localhost:3000/r/demo-restaurant");
        assertThat(ReservationEmailComposer.bookingPageUrl("http://localhost:3000/", null))
                .isEqualTo("http://localhost:3000");
    }

    @Test
    void frenchConfirmationShell_usesFrenchFooter() {
        var composed = ReservationEmailComposer.confirmation(sample("fr", 2, EVENING), "http://localhost:3000");
        String html = new EmailLayout("http://localhost:3000", "support@mesaro.com")
                .render(composed.document());

        assertThat(html).contains("lang=\"fr\"");
        assertThat(html).contains("Une question ?");
        assertThat(html).contains("Envoyé par Mesaro");
        assertThat(html).contains("Ouvrir Mesaro");
        assertThat(html).contains("Réservation confirmée");
        assertThat(html).doesNotContain("Sent by Mesaro");
        assertThat(html).doesNotContain("Questions?");
    }

    private static ReservationEmailData sample(String locale, int partySize, Instant start) {
        return new ReservationEmailData(
                "RES-2026-ABCD1234",
                "Ada",
                "ada@example.com",
                partySize,
                start,
                start.plusSeconds(90 * 60),
                "Europe/Brussels",
                "Demo Bistro",
                "demo-restaurant",
                List.of("T1"),
                "cancel-token",
                locale
        );
    }
}
