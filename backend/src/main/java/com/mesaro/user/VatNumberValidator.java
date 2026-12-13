package com.mesaro.user;

import com.mesaro.common.exception.ValidationException;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Local EU VAT format check. This does not call VIES or any other tax service.
 * A number that passes is stored as format-verified on the account.
 */
public final class VatNumberValidator {

    private static final Map<String, Pattern> PATTERNS = Map.ofEntries(
            Map.entry("AT", Pattern.compile("ATU\\d{8}")),
            Map.entry("BE", Pattern.compile("BE[01]\\d{9}")),
            Map.entry("BG", Pattern.compile("BG\\d{9,10}")),
            Map.entry("CY", Pattern.compile("CY\\d{8}[A-Z]")),
            Map.entry("CZ", Pattern.compile("CZ\\d{8,10}")),
            Map.entry("DE", Pattern.compile("DE\\d{9}")),
            Map.entry("DK", Pattern.compile("DK\\d{8}")),
            Map.entry("EE", Pattern.compile("EE\\d{9}")),
            Map.entry("EL", Pattern.compile("EL\\d{9}")),
            Map.entry("ES", Pattern.compile("ES[A-Z0-9]\\d{7}[A-Z0-9]")),
            Map.entry("FI", Pattern.compile("FI\\d{8}")),
            Map.entry("FR", Pattern.compile("FR[A-Z0-9]{2}\\d{9}")),
            Map.entry("HR", Pattern.compile("HR\\d{11}")),
            Map.entry("HU", Pattern.compile("HU\\d{8}")),
            Map.entry("IE", Pattern.compile("IE\\d{7}[A-Z]{1,2}|IE\\d[A-Z]\\d{5}[A-Z]")),
            Map.entry("IT", Pattern.compile("IT\\d{11}")),
            Map.entry("LT", Pattern.compile("LT(\\d{9}|\\d{12})")),
            Map.entry("LU", Pattern.compile("LU\\d{8}")),
            Map.entry("LV", Pattern.compile("LV\\d{11}")),
            Map.entry("MT", Pattern.compile("MT\\d{8}")),
            Map.entry("NL", Pattern.compile("NL\\d{9}B\\d{2}")),
            Map.entry("PL", Pattern.compile("PL\\d{10}")),
            Map.entry("PT", Pattern.compile("PT\\d{9}")),
            Map.entry("RO", Pattern.compile("RO\\d{2,10}")),
            Map.entry("SE", Pattern.compile("SE\\d{12}")),
            Map.entry("SI", Pattern.compile("SI\\d{8}")),
            Map.entry("SK", Pattern.compile("SK\\d{10}"))
    );

    private VatNumberValidator() {
    }

    public static String requireValid(String raw) {
        String normalized = normalize(raw);
        if (!isValidNormalized(normalized)) {
            throw new ValidationException(
                    "Enter a valid EU VAT number, for example BE0123456749",
                    "vatNumber");
        }
        return normalized;
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String compact = raw.toUpperCase(Locale.ROOT).replaceAll("[\\s.\\-]", "");
        if (compact.startsWith("GR") && compact.length() > 2) {
            return "EL" + compact.substring(2);
        }
        return compact;
    }

    public static boolean isValid(String raw) {
        return isValidNormalized(normalize(raw));
    }

    private static boolean isValidNormalized(String normalized) {
        if (normalized.length() < 4) {
            return false;
        }
        Pattern pattern = PATTERNS.get(normalized.substring(0, 2));
        return pattern != null && pattern.matcher(normalized).matches();
    }
}
