package com.mesaro.billing.vat;

/**
 * @param requestIdentifier may be null or blank. The VIES REST API often returns an empty identifier.
 */
public record ViesCheckResult(ViesOutcome outcome, String requestIdentifier) {

    public ViesCheckResult {
        if (requestIdentifier != null && requestIdentifier.isBlank()) {
            requestIdentifier = null;
        }
    }

    public static ViesCheckResult unavailable() {
        return new ViesCheckResult(ViesOutcome.UNAVAILABLE, null);
    }
}
