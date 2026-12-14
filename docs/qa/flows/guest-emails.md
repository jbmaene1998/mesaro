# Guest Emails

**Status:** FAIL  
**Owner:** CTO  
**Last updated:** 14 December 2026

## Steps

Confirmation, reminder, and cancellation bodies are built with `Locale.ENGLISH`. Restaurant language does not switch NL, FR, or ES. For Spanish, the confirmation subject stays `Reservation Confirmed` and the cancellation subject stays `Your reservation was cancelled` (`ReservationEmailComposer`, `ResendEmailService.sendReservationCancelled`, `SmtpEmailService.sendReservationCancelled`). ICS attachment is built. Real SMTP/Resend delivery was not sent. Owner signup mail is #117, not this flow.

## Evidence

ReservationEmailComposer is English-only. No inbox.

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/90
