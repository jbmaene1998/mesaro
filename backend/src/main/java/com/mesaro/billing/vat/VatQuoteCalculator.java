package com.mesaro.billing.vat;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Spanish IVA at 21% on the €49.99 list price, or 0% reverse charge / out of scope.
 * <p>
 * {@code priceIncludesVat} changes the Spanish gross only. Reverse-charge and
 * out-of-scope customers pay the list price with no VAT. Whether a VAT-inclusive
 * list price should drop to the net for reverse-charge customers is still an open
 * founder question; both flag values keep reverse charge at €49.99.
 * </p>
 */
@Component
public class VatQuoteCalculator {

    public static final int CATALOG_PRICE_CENTS = 4999;
    public static final BigDecimal SPANISH_RATE = new BigDecimal("0.21");
    public static final BigDecimal SPANISH_GROSS_FACTOR = new BigDecimal("1.21");
    public static final int SPANISH_RATE_BPS = 2100;

    public static final String REVERSE_CHARGE_MENTION =
            "Inversión del sujeto pasivo / Reverse charge - art. 196 Directive 2006/112/EC, art. 44";

    public static final String OUT_OF_SCOPE_MENTION =
            "Operación no sujeta al IVA español / Outside the scope of Spanish VAT";

    public static final String SERVICE_DESCRIPTION =
            "Mesaro Professional monthly subscription per restaurant";

    private final BillingTaxProperties properties;

    public VatQuoteCalculator(BillingTaxProperties properties) {
        this.properties = properties;
    }

    public VatQuote quote(String country, String postalCode, VatValidationStatus status, int quantity) {
        return quote(country, postalCode, status, quantity, properties.isPriceIncludesVat());
    }

    public VatQuote quote(String country,
                          String postalCode,
                          VatValidationStatus status,
                          int quantity,
                          boolean priceIncludesVat) {
        if (quantity < 1) {
            throw new IllegalArgumentException("quantity must be at least 1");
        }
        String iso = EuVatTerritory.normalizeCountry(country);
        TaxTreatment treatment = EuVatTerritory.treatment(iso, postalCode, status);
        return switch (treatment) {
            case REVERSE_CHARGE -> zeroRated(TaxTreatment.REVERSE_CHARGE, quantity, priceIncludesVat, REVERSE_CHARGE_MENTION);
            case OUT_OF_SCOPE -> zeroRated(TaxTreatment.OUT_OF_SCOPE, quantity, priceIncludesVat, OUT_OF_SCOPE_MENTION);
            case SPANISH_IVA -> spanish(quantity, priceIncludesVat);
        };
    }

    private static VatQuote zeroRated(TaxTreatment treatment, int quantity, boolean priceIncludesVat, String mention) {
        int gross = CATALOG_PRICE_CENTS * quantity;
        return new VatQuote(treatment, gross, 0, gross, 0, priceIncludesVat, mention);
    }

    private static VatQuote spanish(int quantity, boolean priceIncludesVat) {
        if (priceIncludesVat) {
            int gross = CATALOG_PRICE_CENTS * quantity;
            int net = inclusiveNetCents(gross);
            return new VatQuote(TaxTreatment.SPANISH_IVA, net, gross - net, gross, SPANISH_RATE_BPS, true, null);
        }
        int net = CATALOG_PRICE_CENTS * quantity;
        int vat = exclusiveVatCents(net);
        return new VatQuote(TaxTreatment.SPANISH_IVA, net, vat, net + vat, SPANISH_RATE_BPS, false, null);
    }

    static int exclusiveVatCents(int netCents) {
        BigDecimal net = BigDecimal.valueOf(netCents, 2);
        BigDecimal vat = net.multiply(SPANISH_RATE).setScale(2, RoundingMode.HALF_UP);
        return vat.movePointRight(2).intValueExact();
    }

    static int inclusiveNetCents(int grossCents) {
        BigDecimal gross = BigDecimal.valueOf(grossCents, 2);
        BigDecimal net = gross.divide(SPANISH_GROSS_FACTOR, 2, RoundingMode.HALF_UP);
        return net.movePointRight(2).intValueExact();
    }
}
