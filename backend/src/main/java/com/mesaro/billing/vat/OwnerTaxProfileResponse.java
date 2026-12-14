package com.mesaro.billing.vat;

public record OwnerTaxProfileResponse(
        String country,
        String legalName,
        String addressLine,
        String city,
        String postalCode,
        String vatNumber,
        VatValidationStatus vatValidationStatus,
        TaxTreatment taxTreatment,
        boolean priceIncludesVat,
        int netCents,
        int vatCents,
        int grossCents,
        String reverseChargeMention,
        boolean complete,
        boolean requireEuVatNumber
) {
}
