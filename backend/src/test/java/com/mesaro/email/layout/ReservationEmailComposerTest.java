package com.mesaro.email.layout;

import com.mesaro.email.ReservationEmailData;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReservationEmailComposerTest {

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
                "cancel-token"
        );

        var composed = ReservationEmailComposer.confirmation(data, "http://localhost:3000");
        EmailLayout layout = new EmailLayout("http://localhost:3000", "support@mesaro.com");
        String html = layout.render(composed.document());

        assertThat(composed.subject()).contains("RES-2026-ABCD1234");
        assertThat(composed.plainBody()).contains("cancelToken=cancel-token");
        assertThat(composed.plainBody()).contains("Confirmation Code: RES-2026-ABCD1234");
        assertThat(composed.document().ctaLabel()).isEqualTo("Cancel reservation");
        assertThat(composed.document().ctaUrl()).contains("/r/demo-restaurant/reservation/RES-2026-ABCD1234");
        assertThat(composed.document().ctaUrl()).contains("cancelToken=cancel-token");
        assertThat(html).contains("role=\"presentation\"");
        assertThat(html).contains("Guest &lt;Name&gt;");
        assertThat(html).contains("Demo Bistro");
        assertThat(html).contains("Cancel reservation");
        assertThat(html).contains("/r/demo-restaurant/reservation/RES-2026-ABCD1234");
        assertThat(html).contains("cancelToken=cancel-token");
        assertThat(html).doesNotContain("-------------------");
    }

    @Test
    void confirmation_usesRestaurantWallClockAcrossWinterSummerAndDst() {
        assertConfirmationClock("2026-12-14T10:30:00Z", "Monday, December 14, 2026", "11:30 AM");
        assertConfirmationClock("2026-07-14T09:30:00Z", "Tuesday, July 14, 2026", "11:30 AM");
        assertConfirmationClock("2026-03-29T00:30:00Z", "Sunday, March 29, 2026", "1:30 AM");
        assertConfirmationClock("2026-03-29T01:30:00Z", "Sunday, March 29, 2026", "3:30 AM");
        assertConfirmationClock("2026-10-25T00:30:00Z", "Sunday, October 25, 2026", "2:30 AM");
        assertConfirmationClock("2026-10-25T01:30:00Z", "Sunday, October 25, 2026", "2:30 AM");
        // 00:30 in Brussels is still the previous UTC date.
        assertConfirmationClock("2026-12-13T23:30:00Z", "Monday, December 14, 2026", "12:30 AM");
        assertConfirmationClock("2026-07-13T22:30:00Z", "Tuesday, July 14, 2026", "12:30 AM");
        assertConfirmationClock("2026-10-24T22:30:00Z", "Sunday, October 25, 2026", "12:30 AM");
    }

    @Test
    void reminder_usesRestaurantWallClockAcrossWinterSummerAndDst() {
        assertReminderClock("2026-12-14T10:30:00Z", "Monday, Dec 14 at 11:30");
        assertReminderClock("2026-07-14T09:30:00Z", "Tuesday, Jul 14 at 11:30");
        assertReminderClock("2026-03-29T00:30:00Z", "Sunday, Mar 29 at 01:30");
        assertReminderClock("2026-03-29T01:30:00Z", "Sunday, Mar 29 at 03:30");
        assertReminderClock("2026-10-25T00:30:00Z", "Sunday, Oct 25 at 02:30");
        assertReminderClock("2026-12-13T23:30:00Z", "Monday, Dec 14 at 00:30");
        assertReminderClock("2026-07-13T22:30:00Z", "Tuesday, Jul 14 at 00:30");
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
        String formatted = ReservationEmailComposer.formatReminderLocalTime(
                Instant.parse(startUtc),
                java.time.ZoneId.of("Europe/Brussels"));
        assertThat(formatted).isEqualTo(expected);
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
                "cancel-token"
        );
    }

    @Test
    void reminder_buildsDetailRowsWithoutCta() {
        var composed = ReservationEmailComposer.reminder(
                "Ada",
                "Demo Bistro",
                "RES-1",
                4,
                "Thursday, Jan 15 at 19:00",
                "Europe/Brussels"
        );

        assertThat(composed.document().ctaUrl()).isNull();
        assertThat(composed.document().bodyHtml()).contains("Confirmation");
        assertThat(composed.plainBody()).contains("RES-1");
        assertThat(composed.plainBody()).contains("cancellation link");
    }

    @Test
    void bookingPageUrl_usesSlugWhenPresent() {
        assertThat(ReservationEmailComposer.bookingPageUrl("http://localhost:3000", "demo-restaurant"))
                .isEqualTo("http://localhost:3000/r/demo-restaurant");
        assertThat(ReservationEmailComposer.bookingPageUrl("http://localhost:3000/", null))
                .isEqualTo("http://localhost:3000");
    }
}
