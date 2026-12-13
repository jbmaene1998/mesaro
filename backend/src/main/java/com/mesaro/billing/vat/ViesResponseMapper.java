package com.mesaro.billing.vat;

import java.util.Locale;
import java.util.Set;

/**
 * Maps a VIES HTTP result onto {@link ViesOutcome}. Outages never become "invalid".
 */
public final class ViesResponseMapper {

    private static final Set<String> UNAVAILABLE = Set.of(
            "MS_UNAVAILABLE",
            "MS_MAX_CONCURRENT_REQ",
            "GLOBAL_MAX_CONCURRENT_REQ",
            "TIMEOUT",
            "SERVICE_UNAVAILABLE",
            "SERVER_BUSY",
            "FAULT",
            "GLOBAL_MAX_CONCURRENT_REQ_TIME"
    );

    private ViesResponseMapper() {
    }

    public static ViesCheckResult map(int httpStatus, Boolean valid, String userError, String requestIdentifier) {
        if (httpStatus == 0 || httpStatus == 429 || httpStatus >= 500) {
            return ViesCheckResult.unavailable();
        }
        String error = userError == null ? "" : userError.trim().toUpperCase(Locale.ROOT);
        if (UNAVAILABLE.contains(error)) {
            return ViesCheckResult.unavailable();
        }
        if (Boolean.TRUE.equals(valid) || "VALID".equals(error)) {
            return new ViesCheckResult(ViesOutcome.VALID, blankToNull(requestIdentifier));
        }
        if (httpStatus >= 400) {
            return ViesCheckResult.unavailable();
        }
        return new ViesCheckResult(ViesOutcome.INVALID, blankToNull(requestIdentifier));
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
