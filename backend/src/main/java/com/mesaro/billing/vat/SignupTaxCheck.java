package com.mesaro.billing.vat;

/**
 * Result of a signup tax-id check. Produced before any row is written.
 * Only the number, country and result are kept. Nothing from the VIES body is retained.
 */
public record SignupTaxCheck(boolean required, String country, String vatNumber, ViesOutcome result) {

    public static SignupTaxCheck notRequired() {
        return new SignupTaxCheck(false, null, null, null);
    }
}
