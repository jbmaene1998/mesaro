# Billing

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Checkout session, portal, webhook idempotency, trial expiry, and a 7-day PAST_DUE grace are implemented. Quantity is one unit per restaurant. No live Stripe call: keys are empty and were not added.

## Evidence

BillingServiceTest (21), StripeWebhookControllerTest (8), StripeWebhookIdempotencyTest (1).

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/92
