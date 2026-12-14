package com.mesaro.support;

/**
 * Outbox payload for a support email.
 * Field set is closed: restaurant id, app version, and the signed-in account.
 * Do not add guest or reservation fields.
 */
public record SupportRequestPayload(
        String subject,
        String category,
        String message,
        long restaurantId,
        String appVersion,
        long accountUserId,
        String accountEmail
) {
    public static final String EVENT_TYPE = "SupportRequested";
}
