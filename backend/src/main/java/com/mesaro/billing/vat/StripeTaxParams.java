package com.mesaro.billing.vat;

import com.mesaro.billing.StripeProperties;
import com.stripe.param.CustomerCreateParams;
import com.stripe.param.CustomerUpdateParams;
import com.stripe.param.checkout.SessionCreateParams;

/**
 * Builds Stripe parameters for manual tax rates. Automatic tax (Stripe Tax) stays off.
 */
public final class StripeTaxParams {

    private StripeTaxParams() {
    }

    public static CustomerCreateParams customer(String email,
                                                String fallbackName,
                                                Long restaurantId,
                                                StripeTaxInstruction tax) {
        String name = tax != null && tax.legalName() != null && !tax.legalName().isBlank()
                ? tax.legalName()
                : fallbackName;
        CustomerCreateParams.Builder builder = CustomerCreateParams.builder()
                .setEmail(email)
                .setName(name)
                .putMetadata("mesaro_restaurant_id", String.valueOf(restaurantId))
                .putMetadata("mesaro_product", "Mesaro")
                .setTaxExempt(taxExempt(tax));
        applyAddress(builder, tax);
        if (tax != null && tax.invoiceFooter() != null) {
            builder.setInvoiceSettings(CustomerCreateParams.InvoiceSettings.builder()
                    .setFooter(tax.invoiceFooter())
                    .build());
        }
        if (tax != null && tax.vatNumberForStripe() != null) {
            builder.addTaxIdData(CustomerCreateParams.TaxIdData.builder()
                    .setType(CustomerCreateParams.TaxIdData.Type.EU_VAT)
                    .setValue(tax.vatNumberForStripe())
                    .build());
        }
        return builder.build();
    }

    public static CustomerUpdateParams customerUpdate(StripeTaxInstruction tax) {
        CustomerUpdateParams.Builder builder = CustomerUpdateParams.builder()
                .setTaxExempt(updateTaxExempt(tax));
        if (tax.legalName() != null && !tax.legalName().isBlank()) {
            builder.setName(tax.legalName());
        }
        if (tax.country() != null && !tax.country().isBlank()) {
            builder.setAddress(CustomerUpdateParams.Address.builder()
                    .setCountry(tax.country())
                    .setLine1(tax.addressLine())
                    .setCity(tax.city())
                    .setPostalCode(tax.postalCode())
                    .build());
        }
        if (tax.invoiceFooter() != null) {
            builder.setInvoiceSettings(CustomerUpdateParams.InvoiceSettings.builder()
                    .setFooter(tax.invoiceFooter())
                    .build());
        }
        return builder.build();
    }

    public static SessionCreateParams checkout(StripeProperties properties,
                                               String stripeCustomerId,
                                               long quantity,
                                               StripeTaxInstruction tax,
                                               String spanishTaxRateId) {
        SessionCreateParams.SubscriptionData.Builder subscription =
                SessionCreateParams.SubscriptionData.builder();
        if (tax != null && tax.applySpanishTaxRate()) {
            if (spanishTaxRateId == null || spanishTaxRateId.isBlank()) {
                throw new IllegalStateException("Spanish IVA tax rate id is required");
            }
            subscription.addDefaultTaxRate(spanishTaxRateId);
        }
        return SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.SUBSCRIPTION)
                .setCustomer(stripeCustomerId)
                .setAutomaticTax(SessionCreateParams.AutomaticTax.builder().setEnabled(false).build())
                .setSubscriptionData(subscription.build())
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setPrice(properties.getPriceId())
                        .setQuantity(Math.max(1L, quantity))
                        .build())
                .setSuccessUrl(properties.getSuccessUrl() + "?session_id={CHECKOUT_SESSION_ID}")
                .setCancelUrl(properties.getCancelUrl())
                .build();
    }

    private static void applyAddress(CustomerCreateParams.Builder builder, StripeTaxInstruction tax) {
        if (tax == null || tax.country() == null || tax.country().isBlank()) {
            return;
        }
        builder.setAddress(CustomerCreateParams.Address.builder()
                .setCountry(tax.country())
                .setLine1(tax.addressLine())
                .setCity(tax.city())
                .setPostalCode(tax.postalCode())
                .build());
    }

    public static CustomerCreateParams.TaxExempt taxExempt(StripeTaxInstruction tax) {
        if (tax != null && tax.reverseCharge()) {
            return CustomerCreateParams.TaxExempt.REVERSE;
        }
        return CustomerCreateParams.TaxExempt.NONE;
    }

    public static CustomerUpdateParams.TaxExempt updateTaxExempt(StripeTaxInstruction tax) {
        if (tax != null && tax.reverseCharge()) {
            return CustomerUpdateParams.TaxExempt.REVERSE;
        }
        return CustomerUpdateParams.TaxExempt.NONE;
    }
}
