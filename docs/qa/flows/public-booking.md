# Public Booking

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Guest booking is hold then confirm on `/r/:slug` and the embed route. Party size above the restaurant maximum and past times are rejected in HoldService. XSS and SQL text are stored as data (React escapes on render). No guest account.

## Evidence

BookingFlowIntegrationTest. Playwright multi-browser run not executed this pass.

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/85
