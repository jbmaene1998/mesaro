# Guest Emails

**Status:** FAIL  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Confirmation, reminder, and cancellation bodies are built with `Locale.ENGLISH`. Restaurant language does not switch NL, FR, or ES. ICS attachment is built. Real SMTP/Resend delivery was not sent.

## Evidence

ReservationEmailComposer is English-only. No inbox.

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/90
