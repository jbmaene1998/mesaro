package com.mesaro.email.layout;

/**
 * Owner-facing copy when Stripe payment fails or never confirms.
 * The past-due window matches {@code BillingService.PAST_DUE_GRACE_PERIOD} (7 days).
 */
public final class BillingPaymentEmailComposer {

    public static final String KIND_PAST_DUE = "PAST_DUE";
    public static final String KIND_CHECKOUT_FAILED = "CHECKOUT_FAILED";

    private BillingPaymentEmailComposer() {
    }

    public record Composed(String subject, String plainBody, EmailDocument document) {
    }

    public static String subjectFor(String kind) {
        if (KIND_CHECKOUT_FAILED.equals(kind)) {
            return "Your Mesaro payment did not go through";
        }
        return "Your Mesaro payment failed";
    }

    public static Composed compose(String fullName, String kind, int graceDays, String billingUrl) {
        String displayName = fullName == null || fullName.isBlank() ? "there" : fullName.trim();
        String safeUrl = billingUrl == null ? "" : billingUrl;
        if (KIND_CHECKOUT_FAILED.equals(kind)) {
            return checkoutFailed(displayName, safeUrl);
        }
        return pastDue(displayName, graceDays > 0 ? graceDays : 7, safeUrl);
    }

    private static Composed pastDue(String displayName, int graceDays, String billingUrl) {
        String window = graceDays == 1 ? "1 day" : graceDays + " days";
        String subject = subjectFor(KIND_PAST_DUE);
        String plainBody = """
                Hi %s,

                We could not collect your latest Mesaro subscription payment.

                Your restaurants stay available for %s from the first failed payment so you can fix this. After that, guest booking and other changes stop until the invoice is paid. You can still sign in.

                Update your payment method on the Billing page. That opens the Stripe customer portal, where you can replace the card or retry the invoice:

                %s
                """.formatted(displayName, window, billingUrl);
        EmailDocument document = EmailDocument.of(
                "Payment failed",
                "Update your payment method to keep Mesaro",
                EmailBlocks.paragraph("Hi <strong>" + EmailBlocks.escape(displayName) + "</strong>,")
                        + EmailBlocks.paragraph("We could not collect your latest Mesaro subscription payment.")
                        + EmailBlocks.paragraph("Your restaurants stay available for <strong>"
                        + EmailBlocks.escape(window)
                        + "</strong> from the first failed payment. After that, guest booking and other changes stop until the invoice is paid.")
                        + EmailBlocks.paragraph(
                        "Open Billing and update your payment method. Stripe will ask you to replace the card or pay the open invoice."),
                "Update payment method",
                billingUrl,
                EmailTone.DEFAULT
        );
        return new Composed(subject, plainBody, document);
    }

    private static Composed checkoutFailed(String displayName, String billingUrl) {
        String subject = subjectFor(KIND_CHECKOUT_FAILED);
        String plainBody = """
                Hi %s,

                Stripe could not collect payment for your Mesaro subscription, so it was not activated.

                If your free trial is still running, you can keep using Mesaro until it ends. To start the paid plan, open Billing and subscribe again with a valid payment method:

                %s
                """.formatted(displayName, billingUrl);
        EmailDocument document = EmailDocument.of(
                "Payment not collected",
                "Your Mesaro subscription was not activated",
                EmailBlocks.paragraph("Hi <strong>" + EmailBlocks.escape(displayName) + "</strong>,")
                        + EmailBlocks.paragraph(
                        "Stripe could not collect payment for your Mesaro subscription, so it was not activated.")
                        + EmailBlocks.paragraph(
                        "If your free trial is still running, you can keep using Mesaro until it ends. To start the paid plan, subscribe again from Billing with a valid payment method."),
                "Open billing",
                billingUrl,
                EmailTone.DEFAULT
        );
        return new Composed(subject, plainBody, document);
    }
}
