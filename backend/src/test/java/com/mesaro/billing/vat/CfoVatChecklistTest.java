package com.mesaro.billing.vat;

import com.mesaro.billing.StripeProperties;
import com.mesaro.common.ErrorCode;
import com.mesaro.common.exception.ApiException;
import com.mesaro.common.exception.ValidationException;
import com.mesaro.user.UserAccount;
import com.mesaro.user.UserAccountRepository;
import com.stripe.param.CustomerCreateParams;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

/**
 * CFO checklist for EU VAT. VIES and Stripe are doubles; nothing here calls the live APIs.
 * PRICE_INCLUDES_VAT defaults to false (€49.99 excludes VAT).
 */
@ExtendWith(MockitoExtension.class)
class CfoVatChecklistTest {

    @Mock
    private UserAccountRepository users;
    @Mock
    private VatCheckEvidenceRepository evidence;

    private BillingTaxProperties properties;
    private VatQuoteCalculator calculator;
    private VatProfileService profiles;

    @BeforeEach
    void setUp() {
        properties = new BillingTaxProperties();
        properties.getSeller().setNif("ES-SYNTHETIC-NIF");
        properties.getSeller().setLegalName("Agasari");
        properties.getSeller().setAddressLine("Calle Ejemplo 1");
        properties.getSeller().setPostalCode("29001");
        properties.getSeller().setCity("Malaga");
        properties.getSeller().setCountry("ES");
        calculator = new VatQuoteCalculator(properties);
        profiles = new VatProfileService(users, evidence, new ChecklistViesClient(), calculator, properties);
    }

    @Test
    void defaults_priceExcludesVat_andVatNumberIsNotRequired() {
        BillingTaxProperties defaults = new BillingTaxProperties();
        assertThat(defaults.isPriceIncludesVat()).isFalse();
        assertThat(defaults.isRequireEuVatNumber()).isTrue();
    }

    @Test
    void spanishCustomer_vatExcluded_pays6049() {
        VatQuote quote = calculator.quote("ES", "28001", VatValidationStatus.NONE, 1, false);
        assertThat(quote.treatment()).isEqualTo(TaxTreatment.SPANISH_IVA);
        assertThat(quote.netCents()).isEqualTo(4999);
        assertThat(quote.vatCents()).isEqualTo(1050);
        assertThat(quote.grossCents()).isEqualTo(6049);
        assertThat(quote.vatRateBps()).isEqualTo(2100);
    }

    @Test
    void spanishCustomer_vatIncluded_pays4999() {
        VatQuote quote = calculator.quote("ES", "28013", VatValidationStatus.NONE, 1, true);
        assertThat(quote.treatment()).isEqualTo(TaxTreatment.SPANISH_IVA);
        assertThat(quote.grossCents()).isEqualTo(4999);
        assertThat(quote.netCents()).isEqualTo(4131);
        assertThat(quote.vatCents()).isEqualTo(868);
    }

    @Test
    void euBusinessWithValidVat_pays4999ReverseCharge_forBothPriceFlags() {
        for (boolean priceIncludesVat : new boolean[] {false, true}) {
            VatQuote quote = calculator.quote("BE", "1000", VatValidationStatus.VALID, 1, priceIncludesVat);
            assertThat(quote.treatment()).isEqualTo(TaxTreatment.REVERSE_CHARGE);
            assertThat(quote.grossCents()).isEqualTo(4999);
            assertThat(quote.vatCents()).isZero();
            assertThat(quote.netCents()).isEqualTo(4999);
            assertThat(quote.legalMention()).contains("Inversión del sujeto pasivo");
            assertThat(quote.legalMention()).contains("Reverse charge");
        }
    }

    @Test
    void validBelgianNumber_storesEvidenceAndMapsReverseCharge() {
        UserAccount owner = owner();
        profiles.update(owner, profile("BE", "0123456749"));

        assertThat(owner.getVatValidationStatus()).isEqualTo(VatValidationStatus.VALID);
        assertThat(owner.getVatNumber()).isEqualTo("BE0123456749");
        VatQuote quote = calculator.quote(owner.getBillingCountry(), owner.getBillingPostalCode(),
                owner.getVatValidationStatus(), 1);
        assertThat(quote.treatment()).isEqualTo(TaxTreatment.REVERSE_CHARGE);
        assertThat(quote.grossCents()).isEqualTo(4999);

        VatCheckEvidence stored = captureEvidence();
        assertThat(stored.getResult()).isEqualTo(ViesOutcome.VALID);
        assertThat(stored.getVatNumber()).isEqualTo("BE0123456749");
        assertThat(stored.getCheckedAt()).isNotNull();
        assertThat(stored.getCountryCode()).isEqualTo("BE");
        assertThat(stored.getResult()).isEqualTo(ViesOutcome.VALID);

        StripeTaxInstruction tax = StripeTaxMapper.toInstruction(owner, quote, properties.getSeller());
        assertThat(tax.reverseCharge()).isTrue();
        assertThat(tax.applySpanishTaxRate()).isFalse();
        assertThat(tax.vatNumberForStripe()).isEqualTo("BE0123456749");
        assertThat(tax.invoiceFooter()).contains("Inversión del sujeto pasivo");
        assertThat(StripeTaxParams.taxExempt(tax)).isEqualTo(CustomerCreateParams.TaxExempt.REVERSE);
        assertThat(checkout(tax, null).getAutomaticTax().getEnabled()).isFalse();
        assertThat(checkout(tax, null).getSubscriptionData().getDefaultTaxRates()).isNullOrEmpty();
    }

    @Test
    void invalidVatNumber_doesNotReverseCharge() {
        assertThatThrownBy(() -> profiles.evaluateSignup("FR", "111111111"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getCode())
                .isEqualTo(ErrorCode.VAT_INVALID);
        verify(users, never()).save(any());
        verify(evidence, never()).save(any());

        UserAccount owner = owner();
        owner.setBillingCountry("FR");
        VatQuote quote = calculator.quote("FR", "75001", VatValidationStatus.INVALID, 1, false);
        assertThat(quote.treatment()).isEqualTo(TaxTreatment.SPANISH_IVA);
        assertThat(quote.grossCents()).isEqualTo(6049);
        assertThat(quote.legalMention()).isNull();

        StripeTaxInstruction tax = StripeTaxMapper.toInstruction(owner, quote, properties.getSeller());
        assertThat(tax.reverseCharge()).isFalse();
        assertThat(tax.applySpanishTaxRate()).isTrue();
        assertThat(tax.spanishTaxInclusive()).isFalse();
        assertThat(tax.vatNumberForStripe()).isNull();
        assertThat(checkout(tax, "txr_es").getSubscriptionData().getDefaultTaxRates()).containsExactly("txr_es");
        assertThat(checkout(tax, "txr_es").getAutomaticTax().getEnabled()).isFalse();
    }

    @Test
    void viesUnavailable_blocksSignupAndStoresNothing() {
        UserAccount owner = owner();
        assertThatThrownBy(() -> profiles.evaluateSignup("FR", "222222222"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getCode())
                .isEqualTo(ErrorCode.VIES_UNAVAILABLE);
        verify(users, never()).save(any());
        verify(evidence, never()).save(any());
        assertThat(owner.getVatNumber()).isNull();
    }

    @Test
    void invalidVat_blocksSignupForBelgiumNetherlandsLuxembourgAndFrance() {
        for (String country : new String[] {"BE", "NL", "LU", "FR"}) {
            assertThatThrownBy(() -> profiles.evaluateSignup(country, "111111111"))
                    .isInstanceOf(ApiException.class)
                    .extracting(ex -> ((ApiException) ex).getCode())
                    .isEqualTo(ErrorCode.VAT_INVALID);
        }
        verify(users, never()).save(any());
        verify(evidence, never()).save(any());
    }

    @Test
    void spanishNif_isChecksummedAndDoesNotCallVies() {
        ViesClient vies = org.mockito.Mockito.mock(ViesClient.class);
        VatProfileService local = new VatProfileService(users, evidence, vies, calculator, properties);
        UserAccount owner = owner();
        local.update(owner, profile("ES", "12345678Z"));
        assertThat(owner.getVatValidationStatus()).isEqualTo(VatValidationStatus.VALID);
        assertThat(owner.getVatNumber()).isEqualTo("ES12345678Z");
        verify(vies, never()).check(any(), any());
        VatCheckEvidence stored = captureEvidence();
        assertThat(stored.getCountryCode()).isEqualTo("ES");
        assertThat(stored.getResult()).isEqualTo(ViesOutcome.VALID);
        assertThat(stored.getCheckedAt()).isNotNull();
    }

    @Test
    void spanishCif_rejectsABadChecksumAndStoresNothing() {
        assertThat(SpanishTaxId.isValid("B12345674")).isTrue();
        assertThat(SpanishTaxId.isValid("B12345675")).isFalse();
        assertThatThrownBy(() -> profiles.evaluateSignup("ES", "B12345675"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getCode())
                .isEqualTo(ErrorCode.VAT_INVALID);
        verify(evidence, never()).save(any());
    }

    @Test
    void spanishInvoiceShowsSellerNifAddressAndCustomerNif() {
        UserAccount owner = owner();
        owner.setBillingCountry("ES");
        owner.setBillingLegalName("Casa Pepe SL");
        owner.setBillingAddressLine("Calle Mayor 1");
        owner.setBillingCity("Madrid");
        owner.setBillingPostalCode("28001");
        owner.setVatNumber("ESA00000000");
        VatQuote quote = calculator.quote("ES", "28001", VatValidationStatus.NONE, 1, false);
        StripeTaxInstruction tax = StripeTaxMapper.toInstruction(owner, quote, properties.getSeller());
        assertThat(tax.invoiceFooter()).contains("ES-SYNTHETIC-NIF");
        assertThat(tax.invoiceFooter()).contains("Calle Ejemplo 1");
        assertThat(tax.invoiceFooter()).contains("29001");
        assertThat(tax.invoiceFooter()).contains("Malaga");
        assertThat(tax.invoiceFooter()).contains("ESA00000000");
        assertThat(tax.vatNumberForStripe()).isEqualTo("ESA00000000");
    }

    @Test
    void fullRefund_creditNoteCopiesTheSpanishVatSplit() {
        CreditNoteAmounts amounts = CreditNoteAmounts.forRefund(4999, 1050, 6049, 6049);
        assertThat(amounts.netCents()).isEqualTo(4999);
        assertThat(amounts.vatCents()).isEqualTo(1050);
        assertThat(amounts.grossCents()).isEqualTo(6049);
    }

    @Test
    void inclusiveSpanishRefund_splitsVatInside4999() {
        CreditNoteAmounts amounts = CreditNoteAmounts.forRefund(4131, 868, 4999, 4999);
        assertThat(amounts.netCents()).isEqualTo(4131);
        assertThat(amounts.vatCents()).isEqualTo(868);
        assertThat(amounts.grossCents()).isEqualTo(4999);
    }

    @Test
    void requireFlagOff_allowsSignupWithoutAVatNumber() {
        properties.setRequireEuVatNumber(false);
        assertThat(profiles.evaluateSignup(null, null).required()).isFalse();
        assertThat(profiles.evaluateSignup("BE", null).required()).isFalse();
    }

    @Test
    void requireFlagOn_blocksCheckoutUntilTheNumberIsValid() {
        UserAccount owner = owner();
        owner.setBillingCountry("BE");
        owner.setBillingLegalName("Brasserie");
        owner.setBillingAddressLine("Rue du Marché 1");
        owner.setBillingCity("Bruxelles");
        owner.setBillingPostalCode("1000");
        owner.setVatValidationStatus(VatValidationStatus.NONE);
        assertThatThrownBy(() -> profiles.requireForCheckout(owner))
                .isInstanceOf(ApiException.class);

        properties.setRequireEuVatNumber(false);
        StripeTaxInstruction tax = profiles.requireForCheckout(owner);
        assertThat(tax.reverseCharge()).isFalse();
        assertThat(tax.applySpanishTaxRate()).isTrue();
    }

    @Test
    void requireEuVatNumber_allowsCheckoutWhenTheNumberIsValid() {
        properties.setRequireEuVatNumber(true);
        UserAccount owner = owner();
        profiles.update(owner, profile("NL", "0123456749"));
        StripeTaxInstruction tax = profiles.requireForCheckout(owner);
        assertThat(tax.reverseCharge()).isTrue();
    }

    @Test
    void canariasAndNonEu_areOutOfScope() {
        assertThat(calculator.quote("ES", "35001", VatValidationStatus.VALID, 1).treatment())
                .isEqualTo(TaxTreatment.OUT_OF_SCOPE);
        assertThat(calculator.quote("US", "10001", VatValidationStatus.NONE, 1).treatment())
                .isEqualTo(TaxTreatment.OUT_OF_SCOPE);
        assertThat(calculator.quote("US", "10001", VatValidationStatus.NONE, 1).grossCents()).isEqualTo(4999);
    }

    @Test
    void viesMapper_unavailableIsNotInvalid() {
        assertThat(ViesResponseMapper.map(200, false, "MS_UNAVAILABLE", "").outcome())
                .isEqualTo(ViesOutcome.UNAVAILABLE);
        assertThat(ViesResponseMapper.map(503, null, null, null).outcome())
                .isEqualTo(ViesOutcome.UNAVAILABLE);
        assertThat(ViesResponseMapper.map(200, false, "INVALID", "id-1").outcome())
                .isEqualTo(ViesOutcome.INVALID);
        assertThat(ViesResponseMapper.map(200, true, "VALID", "  ").requestIdentifier()).isNull();
    }

    private SessionCreateParams checkout(StripeTaxInstruction tax, String taxRateId) {
        StripeProperties stripe = new StripeProperties();
        stripe.setPriceId("price_test_synthetic");
        stripe.setSuccessUrl("http://localhost:5173/billing/success");
        stripe.setCancelUrl("http://localhost:5173/billing/cancel");
        return StripeTaxParams.checkout(stripe, "cus_test", 1, tax, taxRateId);
    }

    private VatCheckEvidence captureEvidence() {
        ArgumentCaptor<VatCheckEvidence> captor = ArgumentCaptor.forClass(VatCheckEvidence.class);
        verify(evidence).save(captor.capture());
        return captor.getValue();
    }

    private UserAccount owner() {
        UserAccount owner = spy(new UserAccount("owner@example.com", "hash"));
        lenient().doReturn(7L).when(owner).getId();
        return owner;
    }

    private static OwnerTaxProfileRequest profile(String country, String vat) {
        return new OwnerTaxProfileRequest(country, "Brasserie SA", "Rue du Marché 1", "Bruxelles", "1000", vat);
    }

    /**
     * Stand-in for VIES. The Stripe test ids from the CFO checklist are recognised here,
     * and no HTTP client is used.
     */
    private static final class ChecklistViesClient implements ViesClient {
        @Override
        public ViesCheckResult check(String viesCountryCode, String nationalNumber) {
            if (nationalNumber.endsWith("222222222")) {
                return ViesCheckResult.unavailable();
            }
            if (nationalNumber.endsWith("111111111")) {
                return new ViesCheckResult(ViesOutcome.INVALID, null);
            }
            if ("00000000".equals(nationalNumber)) {
                return new ViesCheckResult(ViesOutcome.VALID, "");
            }
            return new ViesCheckResult(ViesOutcome.VALID, "VIES-REQ-1");
        }
    }
}
