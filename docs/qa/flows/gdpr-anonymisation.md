# Gdpr Anonymisation

**Status:** FAIL  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Reservation name, email, phone, and notes are anonymised 365 days after the visit for completed, no-show, and cancelled rows. Email-log recipient is rewritten after that. Outbox payload and historical log files are not cleared. New mail logs mask addresses.

## Evidence

GdprRetentionServiceTest (2). Full erasure grep BLOCKED (no long-running server log captured).

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/94
