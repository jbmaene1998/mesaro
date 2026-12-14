package com.mesaro.email;

import com.mesaro.email.layout.EmailBlocks;
import com.mesaro.email.layout.EmailDocument;
import com.mesaro.email.layout.EmailTone;

import java.util.LinkedHashMap;

/**
 * Support inbox copy. The arguments are the owner account, restaurant id, and app version.
 * Guest names and reservation details are not accepted here.
 */
public final class SupportRequestMail {

    private SupportRequestMail() {
    }

    public static String subject(String category, String subject) {
        String safeCategory = category == null || category.isBlank() ? "OTHER" : category.trim();
        String safeSubject = subject == null ? "" : subject.trim().replaceAll("\\s+", " ");
        String combined = "Mesaro support [" + safeCategory + "] " + safeSubject;
        return combined.length() <= 180 ? combined : combined.substring(0, 180);
    }

    public static String plainBody(String replyToEmail,
                                   String category,
                                   String subject,
                                   String message,
                                   long restaurantId,
                                   String appVersion) {
        return """
                Support request

                Restaurant id: %d
                App version: %s
                Account email: %s
                Category: %s
                Subject: %s

                Message:
                %s
                """.formatted(
                restaurantId,
                appVersion == null ? "" : appVersion,
                replyToEmail == null ? "" : replyToEmail,
                category == null ? "" : category,
                subject == null ? "" : subject,
                message == null ? "" : message
        );
    }

    public static EmailDocument document(String replyToEmail,
                                         String category,
                                         String subject,
                                         String message,
                                         long restaurantId,
                                         String appVersion) {
        LinkedHashMap<String, String> rows = new LinkedHashMap<>();
        rows.put("Restaurant id", Long.toString(restaurantId));
        rows.put("App version", appVersion == null ? "" : appVersion);
        rows.put("Account email", replyToEmail == null ? "" : replyToEmail);
        rows.put("Category", category == null ? "" : category);
        rows.put("Subject", subject == null ? "" : subject);
        String body = EmailBlocks.detailRows(rows)
                + EmailBlocks.paragraph("<strong>Message</strong>")
                + EmailBlocks.paragraph(EmailBlocks.nl2br(message == null ? "" : message));
        return EmailDocument.of(
                "Support request",
                "In-app support request",
                body,
                null,
                null,
                EmailTone.DEFAULT
        );
    }
}
