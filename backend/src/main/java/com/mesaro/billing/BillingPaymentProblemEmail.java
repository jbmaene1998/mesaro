package com.mesaro.billing;

/**
 * Outbox payload for an owner email about a failed or unconfirmed Stripe payment.
 * Sent by {@code OutboxWorker}; deduped by the outbox row key.
 */
public record BillingPaymentProblemEmail(
        String toEmail,
        String fullName,
        String kind,
        int graceDays
) {
    public static final String EVENT_TYPE = "BillingPaymentFailed";
}
