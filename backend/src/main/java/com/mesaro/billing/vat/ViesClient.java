package com.mesaro.billing.vat;

/**
 * Checks an EU VAT number. Implementations must not throw for outages:
 * return {@link ViesOutcome#UNAVAILABLE} instead.
 */
public interface ViesClient {

    /**
     * @param viesCountryCode two-letter VIES country code ({@code EL} for Greece)
     * @param nationalNumber  VAT number without the country prefix
     */
    ViesCheckResult check(String viesCountryCode, String nationalNumber);
}
