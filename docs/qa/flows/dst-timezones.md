# Dst Timezones

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Spring-forward gaps are rejected (422). Europe/Brussels and Europe/Madrid use the same EU transition as each other; the automated gap test uses America/New_York plus TimeService. A one-minute duration keeps 01:59 and 03:01 from overlapping across the missing hour. Madrid was not given a separate test method.

## Evidence

DstBookingIntegrationTest, TimeServiceDstTest (3).

## Linked issues

None
