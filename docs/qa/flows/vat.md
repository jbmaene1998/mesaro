# Vat

**Status:** FAIL  
**Owner:** CTO  
**Last updated:** 13 December 2026

## Steps

NOT IMPLEMENTED. Checkout does not collect a VAT ID, does not set Stripe Tax, does not add 21% IVA, and does not print reverse charge. €49.99 is the price id amount only. Invoice numbers are not sequenced in this database. Failed renewal, cancellation, and refund do not create an Agasari credit note.

## Evidence

StripeService.createCheckoutSession source. No Stripe test key in the environment.

## Linked issues

https://github.com/jbmaene1998/mesaro/issues/92
