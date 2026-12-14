package com.mesaro.billing.vat;

/**
 * Spanish NIF, NIE and CIF checksum. This is a local check. VIES is not called.
 */
public final class SpanishTaxId {

    private static final String NIF_LETTERS = "TRWAGMYFPDXBNJZSQVHLCKE";
    private static final String CIF_LETTERS = "JABCDEFGHI";
    /** Control character is a letter. */
    private static final String CIF_LETTER_TYPES = "NPQRSW";
    /** Control character is a digit. */
    private static final String CIF_DIGIT_TYPES = "ABEH";

    private SpanishTaxId() {
    }

    public static boolean isValid(String nationalNumber) {
        if (nationalNumber == null) {
            return false;
        }
        String value = nationalNumber.trim().toUpperCase();
        if (value.startsWith("ES") && value.length() > 2) {
            value = value.substring(2);
        }
        return isNif(value) || isNie(value) || isCif(value);
    }

    private static boolean isNif(String value) {
        if (!value.matches("\\d{8}[A-Z]")) {
            return false;
        }
        int number = Integer.parseInt(value.substring(0, 8));
        return value.charAt(8) == NIF_LETTERS.charAt(number % 23);
    }

    private static boolean isNie(String value) {
        if (!value.matches("[XYZ]\\d{7}[A-Z]")) {
            return false;
        }
        char prefix = value.charAt(0);
        String digits = (prefix == 'X' ? "0" : prefix == 'Y' ? "1" : "2") + value.substring(1, 8);
        int number = Integer.parseInt(digits);
        return value.charAt(8) == NIF_LETTERS.charAt(number % 23);
    }

    private static boolean isCif(String value) {
        if (!value.matches("[ABCDEFGHJNPQRSUVW]\\d{7}[0-9A-J]")) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 7; i++) {
            int digit = value.charAt(i + 1) - '0';
            if (i % 2 == 0) {
                int doubled = digit * 2;
                sum += doubled / 10 + doubled % 10;
            } else {
                sum += digit;
            }
        }
        int control = (10 - (sum % 10)) % 10;
        char expectedDigit = (char) ('0' + control);
        char expectedLetter = CIF_LETTERS.charAt(control);
        char actual = value.charAt(8);
        char type = value.charAt(0);
        if (CIF_LETTER_TYPES.indexOf(type) >= 0) {
            return actual == expectedLetter;
        }
        if (CIF_DIGIT_TYPES.indexOf(type) >= 0) {
            return actual == expectedDigit;
        }
        return actual == expectedDigit || actual == expectedLetter;
    }
}
