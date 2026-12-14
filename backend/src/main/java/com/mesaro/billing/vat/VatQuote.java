package com.mesaro.billing.vat;

/**
 * Amounts for one subscription invoice (quantity already applied), in euro cents.
 */
public record VatQuote(
        TaxTreatment treatment,
        int netCents,
        int vatCents,
        int grossCents,
        int vatRateBps,
        boolean priceIncludesVat,
        String legalMention
) {
    public boolean reverseCharge() {
        return treatment == TaxTreatment.REVERSE_CHARGE;
    }
}
