package com.mesaro.billing.vat;

/**
 * Stored on the owner. {@link #PENDING} means VIES did not answer: Spanish VAT
 * applies until a later check returns {@link #VALID}.
 */
public enum VatValidationStatus {
    NONE,
    PENDING,
    VALID,
    INVALID,
    UNAVAILABLE
}
