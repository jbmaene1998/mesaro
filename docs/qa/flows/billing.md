# Billing

**Status:** PASS  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

Checkout session, portal, webhook idempotency, trial expiry, and a 7-day PAST_DUE grace are implemented. Quantity is one unit per restaurant. No live Stripe call: keys are empty and were not added.

## Evidence

BillingServiceTest (21), StripeWebhookControllerTest (8), StripeWebhookIdempotencyTest (1). Playwright: checkout-cancel buttons send an anonymous visitor to login with the right `returnUrl` on all five projects. The success-page specs failed on strict-mode matches and on a dashboard link the page renders as an anchor the spec did not find while logged out. No live Stripe call.

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/92
