# Confirmation and cancellation

Status: FAIL
Owner: CTO
Last updated: 2026-12-13

Hold confirm `/r/:slug/confirm/:token`, then the in-page confirmation, then `/r/:slug/reservation/:code`.

Confirm collects name, email, phone, and notes. Errors were not tied to fields and the orange hold warning was 3.30:1 (**2.1 AA** 1.4.3 and 4.1.3). The non-colour change adds `aria-invalid`, `aria-describedby`, and `role="alert"`. Success is a polite live region.

The confirmation itself is clear: code, date, party, shift, add to calendar. It does not link to cancel or change. Cancel works when the session token is present: the dialog names the code and offers to keep it. A link without the token explains that the email link is required. That error sat at 4.19:1 on the tinted panel until the error red was darkened.

Guest modify: **BLOCKED**. No page. Staff change the booking from the reservation detail.

Screenshots: [confirmation](../screenshots/confirmation.png), [cancel](../screenshots/cancel.png).
