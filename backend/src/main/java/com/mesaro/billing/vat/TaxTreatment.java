package com.mesaro.billing.vat;

public enum TaxTreatment {
    /** Spanish mainland / Balearics. IVA at 21%. */
    SPANISH_IVA,
    /** EU business outside Spain with a VIES-valid VAT number. 0%, customer accounts for VAT. */
    REVERSE_CHARGE,
    /** Non-EU, or Canarias, Ceuta and Melilla. No Spanish IVA. */
    OUT_OF_SCOPE
}
