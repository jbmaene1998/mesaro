# Holds Concurrency

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

One table cannot be held twice. Concurrent hold tests expect one 201 and the rest 409. Expired holds are skipped by cleanup when the row is locked (`FOR UPDATE SKIP LOCKED`).

## Evidence

BookingConcurrencyIntegrationTest (53) and HoldConfirmCleanupRaceIntegrationTest on dev. Rate limiter is off in the test profile so the suite does not return 429.

## Linked issues

None
