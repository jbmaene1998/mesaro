# Public Booking

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Guest booking is hold then confirm on `/r/:slug` and the embed route. Party size above the restaurant maximum and past times are rejected in HoldService. XSS and SQL text are stored as data (React escapes on render). No guest account. The demo restaurant locale is `es-ES`, so the page opens in Spanish until the language control is set to English.

## Evidence

`Guest can book a reservation` passed on Chromium, Firefox, WebKit, Pixel 7, and iPhone 14 (13 Dec 2026, local seed). BookingFlowIntegrationTest covers the API. Two embed confirmation specs failed on every browser because their locators match more than one heading.

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/85
