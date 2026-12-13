package com.mesaro.billing.vat;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * VAT pricing flag and seller identity printed on invoices.
 * The seller NIF default is a placeholder, not a registered tax id.
 */
@Component
@ConfigurationProperties(prefix = "app.billing")
public class BillingTaxProperties {

    /**
     * When false (the default), €49.99 excludes VAT: Spanish customers pay €60.49
     * and a VIES-valid EU business pays €49.99 under reverse charge.
     * When true, €49.99 is the Spanish gross (base €41.31, IVA €8.68).
     * Bound from {@code PRICE_INCLUDES_VAT}.
     */
    private boolean priceIncludesVat = false;

    /**
     * When true (the default), signup requires a VIES-valid EU VAT number, or a
     * checksum-valid Spanish NIF/CIF. VIES downtime blocks signup. Set false to
     * switch the requirement off.
     * Bound from {@code REQUIRE_EU_VAT_NUMBER}.
     */
    private boolean requireEuVatNumber = true;

    /** When false, {@link DisabledViesClient} is used and no HTTP call is made. */
    private boolean viesEnabled = true;

    private String viesUrl = "https://ec.europa.eu/taxation_customs/vies/rest-api/check-vat-number";

    private Seller seller = new Seller();

    public boolean isPriceIncludesVat() {
        return priceIncludesVat;
    }

    public void setPriceIncludesVat(boolean priceIncludesVat) {
        this.priceIncludesVat = priceIncludesVat;
    }

    public boolean isRequireEuVatNumber() {
        return requireEuVatNumber;
    }

    public void setRequireEuVatNumber(boolean requireEuVatNumber) {
        this.requireEuVatNumber = requireEuVatNumber;
    }

    public boolean isViesEnabled() {
        return viesEnabled;
    }

    public void setViesEnabled(boolean viesEnabled) {
        this.viesEnabled = viesEnabled;
    }

    public String getViesUrl() {
        return viesUrl;
    }

    public void setViesUrl(String viesUrl) {
        this.viesUrl = viesUrl;
    }

    public Seller getSeller() {
        return seller;
    }

    public void setSeller(Seller seller) {
        this.seller = seller == null ? new Seller() : seller;
    }

    public static class Seller {
        private String legalName = "Agasari";
        private String nif = "ES-NIF-NOT-SET";
        private String addressLine = "Calle Ejemplo 1";
        private String city = "Malaga";
        private String postalCode = "29001";
        private String country = "ES";

        public String getLegalName() {
            return legalName;
        }

        public void setLegalName(String legalName) {
            this.legalName = legalName;
        }

        public String getNif() {
            return nif;
        }

        public void setNif(String nif) {
            this.nif = nif;
        }

        public String getAddressLine() {
            return addressLine;
        }

        public void setAddressLine(String addressLine) {
            this.addressLine = addressLine;
        }

        public String getCity() {
            return city;
        }

        public void setCity(String city) {
            this.city = city;
        }

        public String getPostalCode() {
            return postalCode;
        }

        public void setPostalCode(String postalCode) {
            this.postalCode = postalCode;
        }

        public String getCountry() {
            return country;
        }

        public void setCountry(String country) {
            this.country = country;
        }

        public String addressBlock() {
            return addressLine + ", " + postalCode + " " + city + ", " + country;
        }
    }
}
