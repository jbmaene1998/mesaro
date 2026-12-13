package com.mesaro.email.layout;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BillingPaymentEmailComposerTest {

    @Test
    void pastDueExplainsGraceAndHowToUpdatePayment() {
        BillingPaymentEmailComposer.Composed composed = BillingPaymentEmailComposer.compose(
                "Ada",
                BillingPaymentEmailComposer.KIND_PAST_DUE,
                7,
                "https://mesaro.test/settings/billing");

        assertThat(composed.subject()).contains("payment failed");
        assertThat(composed.plainBody()).contains("Ada");
        assertThat(composed.plainBody()).contains("7 days");
        assertThat(composed.plainBody()).contains("https://mesaro.test/settings/billing");
        assertThat(composed.plainBody()).containsIgnoringCase("payment method");
        assertThat(composed.document().ctaUrl()).isEqualTo("https://mesaro.test/settings/billing");
    }

    @Test
    void checkoutFailureDoesNotPromiseGraceAccess() {
        BillingPaymentEmailComposer.Composed composed = BillingPaymentEmailComposer.compose(
                null,
                BillingPaymentEmailComposer.KIND_CHECKOUT_FAILED,
                0,
                "https://mesaro.test/settings/billing");

        assertThat(composed.subject()).contains("did not go through");
        assertThat(composed.plainBody()).contains("not activated");
        assertThat(composed.plainBody()).contains("https://mesaro.test/settings/billing");
        assertThat(composed.plainBody()).doesNotContain("7 days");
    }
}
