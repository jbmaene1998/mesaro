package com.mesaro.billing.vat;

import com.mesaro.user.UserAccount;

public final class StripeTaxMapper {

    private StripeTaxMapper() {
    }

    public static StripeTaxInstruction toInstruction(UserAccount owner, VatQuote quote, BillingTaxProperties.Seller seller) {
        boolean reverse = quote.reverseCharge();
        boolean spanish = quote.treatment() == TaxTreatment.SPANISH_IVA;
        String vatForStripe = vatNumberForStripe(owner, quote);
        String footer = footer(quote, seller, vatForStripe);
        return new StripeTaxInstruction(
                quote.treatment(),
                spanish,
                quote.priceIncludesVat(),
                reverse,
                footer,
                firstNonBlank(owner.getBillingLegalName(), owner.getFullName(), owner.getEmail()),
                firstNonBlank(EuVatTerritory.normalizeCountry(owner.getBillingCountry()), "ES"),
                blankToEmpty(owner.getBillingAddressLine()),
                blankToEmpty(owner.getBillingCity()),
                blankToEmpty(owner.getBillingPostalCode()),
                vatForStripe
        );
    }

    /**
     * The number is sent to Stripe when it should appear on the PDF: a validated
     * EU VAT number, or a Spanish NIF. An invalid or still-pending number stays
     * off the Stripe customer so it is not presented as confirmed.
     */
    static String vatNumberForStripe(UserAccount owner, VatQuote quote) {
        String stored = owner.getVatNumber();
        if (stored == null || stored.isBlank()) {
            return null;
        }
        if (quote.reverseCharge()) {
            return stored;
        }
        if (quote.treatment() == TaxTreatment.SPANISH_IVA && "ES".equals(EuVatTerritory.normalizeCountry(owner.getBillingCountry()))) {
            return stored;
        }
        return null;
    }

    static String footer(VatQuote quote, BillingTaxProperties.Seller seller, String customerVat) {
        StringBuilder footer = new StringBuilder();
        footer.append(seller.getLegalName())
                .append(" — NIF: ")
                .append(seller.getNif())
                .append("\n")
                .append(seller.addressBlock());
        if (customerVat != null && quote.treatment() == TaxTreatment.SPANISH_IVA) {
            footer.append("\nCustomer NIF: ").append(customerVat);
        }
        if (quote.legalMention() != null) {
            footer.append("\n").append(quote.legalMention());
        }
        return footer.toString();
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return "Customer";
    }

    private static String blankToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
