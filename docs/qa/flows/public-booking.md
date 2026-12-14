# Public Booking

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 14 December 2026

## Steps

Guest booking is hold then confirm on `/r/:slug` and the embed route. Party size above the restaurant maximum and past times are rejected in HoldService. XSS and SQL text are stored as data (React escapes on render). No guest account. The demo restaurant locale is `es-ES`, so the page opens in Spanish until the language control is set to English.

## Evidence

`Guest can book a reservation` passed on Chromium, Firefox, WebKit, Pixel 7, and iPhone 14 (13 Dec 2026, local seed). BookingFlowIntegrationTest covers the API. Two embed confirmation specs failed on every browser because their locators match more than one heading.

## Spanish (es)

| Check | Result |
|-------|--------|
| Page opens in Spanish on the `es-ES` demo restaurant | PASS. Playwright `Guest booking page renders in Spanish` on Chromium, Firefox, WebKit, Pixel 7, and iPhone 14 (14 Dec 2026, local seed) |
| Date, party size, availability, slot list, confirm form | PASS for translation. Visible copy is `Fecha`, `Tamano del grupo`, `Ver disponibilidad`, `Elige un horario`, `disponible`, `Nombre`, `Correo`, `Confirmar reserva`. English `Check Availability`, `Party Size`, `Confirm Reservation`, and `Hold Timer` are absent |
| Accents | FAIL #86 (`numero`, `Tamano`, `Telefono`) |
| Confirm-form validation | FAIL #115. Short name, bad email, bad phone, and long notes stay English |

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/85
https://github.com/jbmaene1998/mesaro/issues/86
https://github.com/jbmaene1998/mesaro/issues/115
