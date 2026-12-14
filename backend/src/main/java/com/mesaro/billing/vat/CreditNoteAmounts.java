package com.mesaro.billing.vat;

/**
 * VAT split on a credit note. A full credit copies the original split.
 * A partial credit takes VAT in proportion to the refunded gross, half-up.
 */
public record CreditNoteAmounts(int netCents, int vatCents, int grossCents) {

    public static CreditNoteAmounts forRefund(int originalNet, int originalVat, int originalGross, int refundedGross) {
        if (refundedGross <= 0) {
            throw new IllegalArgumentException("refunded gross must be positive");
        }
        if (refundedGross >= originalGross) {
            return new CreditNoteAmounts(originalNet, originalVat, originalGross);
        }
        int vat = (int) ((originalVat * (long) refundedGross + (originalGross / 2L)) / originalGross);
        if (vat > refundedGross) {
            vat = refundedGross;
        }
        return new CreditNoteAmounts(refundedGross - vat, vat, refundedGross);
    }
}
