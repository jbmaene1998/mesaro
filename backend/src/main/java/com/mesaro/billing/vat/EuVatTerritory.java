package com.mesaro.billing.vat;

import java.util.Locale;
import java.util.Set;

/**
 * EU VAT territory for a Spanish seller. Canarias, Ceuta and Melilla are Spain
 * for ISO country codes but outside EU VAT territory (postal-code prefixes 35, 38, 51, 52).
 */
public final class EuVatTerritory {

    private static final Set<String> EU_ISO = Set.of(
            "AT", "BE", "BG", "HR", "CY", "CZ", "DK", "EE", "FI", "FR", "DE", "GR",
            "HU", "IE", "IT", "LV", "LT", "LU", "MT", "NL", "PL", "PT", "RO", "SK",
            "SI", "ES", "SE"
    );

    private EuVatTerritory() {
    }

    public static String normalizeCountry(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim().toUpperCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            return null;
        }
        if ("EL".equals(trimmed)) {
            return "GR";
        }
        return trimmed;
    }

    public static String viesCountryCode(String isoCountry) {
        if ("GR".equals(isoCountry)) {
            return "EL";
        }
        return isoCountry;
    }

    public static boolean isEuMember(String isoCountry) {
        return isoCountry != null && EU_ISO.contains(isoCountry);
    }

    public static boolean isSpanishSpecialTerritory(String isoCountry, String postalCode) {
        if (!"ES".equals(isoCountry)) {
            return false;
        }
        String postal = digits(postalCode);
        return postal.startsWith("35")
                || postal.startsWith("38")
                || postal.startsWith("51")
                || postal.startsWith("52");
    }

    /** EU customer established outside Spain, so a VIES-valid VAT number can reverse-charge. */
    public static boolean reverseChargeCandidate(String isoCountry, String postalCode) {
        return isEuMember(isoCountry)
                && !"ES".equals(isoCountry)
                && !isSpanishSpecialTerritory(isoCountry, postalCode);
    }

    public static TaxTreatment treatment(String isoCountry, String postalCode, VatValidationStatus status) {
        if (isoCountry == null || isoCountry.isBlank()) {
            return TaxTreatment.SPANISH_IVA;
        }
        if (isSpanishSpecialTerritory(isoCountry, postalCode) || !isEuMember(isoCountry)) {
            return TaxTreatment.OUT_OF_SCOPE;
        }
        if ("ES".equals(isoCountry)) {
            return TaxTreatment.SPANISH_IVA;
        }
        if (status == VatValidationStatus.VALID) {
            return TaxTreatment.REVERSE_CHARGE;
        }
        // Invalid, missing, or VIES still pending: do not reverse-charge.
        return TaxTreatment.SPANISH_IVA;
    }

    private static String digits(String postalCode) {
        if (postalCode == null) {
            return "";
        }
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < postalCode.length(); i++) {
            char c = postalCode.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            }
        }
        return digits.toString();
    }
}
