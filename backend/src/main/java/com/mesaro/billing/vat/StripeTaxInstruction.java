package com.mesaro.billing.vat;

/**
 * What to send to Stripe instead of Stripe Tax: a manual 21% rate, or
 * {@code tax_exempt=reverse} with no tax rate.
 */
public record StripeTaxInstruction(
        TaxTreatment treatment,
        boolean applySpanishTaxRate,
        boolean spanishTaxInclusive,
        boolean reverseCharge,
        String invoiceFooter,
        String legalName,
        String country,
        String addressLine,
        String city,
        String postalCode,
        String vatNumberForStripe
) {
}
