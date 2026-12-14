package com.mesaro.billing.vat;

import java.util.Locale;

/**
 * Normalises a VAT number to the VIES country code plus the national part.
 * A prefix that does not match the billing country is rejected by the caller.
 */
public final class VatNumberParser {

    public record ParsedVat(String viesCountryCode, String nationalNumber, String stored) {
    }

    private VatNumberParser() {
    }

    public static String compact(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                out.append(Character.toUpperCase(c));
            }
        }
        return out.toString();
    }

    public static ParsedVat parse(String raw, String billingCountryIso) {
        String compact = compact(raw);
        String billingIso = EuVatTerritory.normalizeCountry(billingCountryIso);
        if (compact.length() >= 3 && Character.isLetter(compact.charAt(0)) && Character.isLetter(compact.charAt(1))) {
            String prefix = compact.substring(0, 2);
            String national = compact.substring(2);
            String vies = "GR".equals(prefix) ? "EL" : prefix;
            return new ParsedVat(vies, national, vies + national);
        }
        String vies = billingIso == null ? "" : EuVatTerritory.viesCountryCode(billingIso);
        return new ParsedVat(vies, compact, vies + compact);
    }

    public static boolean prefixMatchesBillingCountry(ParsedVat parsed, String billingCountryIso) {
        String billingIso = EuVatTerritory.normalizeCountry(billingCountryIso);
        if (billingIso == null || parsed.viesCountryCode() == null || parsed.viesCountryCode().isBlank()) {
            return false;
        }
        return EuVatTerritory.viesCountryCode(billingIso).equals(parsed.viesCountryCode().toUpperCase(Locale.ROOT));
    }
}
