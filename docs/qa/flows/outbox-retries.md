# Outbox Retries

**Status:** FAIL  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Outbox insert, worker, retry, and dead-letter exist. Retention deletes processed outbox rows older than 365 days but does not redact guest email, name, or cancel token in payloads that are still queued.

## Evidence

GdprRetentionService and OutboxWorker source. Log grep of a running server was not done.

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/94
