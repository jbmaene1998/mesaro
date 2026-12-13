package com.mesaro.email.layout;

/**
 * Content payload for the shared HTML email shell.
 *
 * @param language BCP 47 language tag for the HTML document. Guest mail uses the
 *                 restaurant language. Other mail stays English.
 */
public record EmailDocument(
        String title,
        String preheader,
        String leadHtml,
        String bodyHtml,
        String ctaLabel,
        String ctaUrl,
        EmailTone tone,
        String language
) {
    public EmailDocument {
        if (tone == null) {
            tone = EmailTone.DEFAULT;
        }
        if (bodyHtml == null) {
            bodyHtml = "";
        }
        language = sanitizeLanguage(language);
    }

    public EmailDocument(String title,
                         String preheader,
                         String leadHtml,
                         String bodyHtml,
                         String ctaLabel,
                         String ctaUrl,
                         EmailTone tone) {
        this(title, preheader, leadHtml, bodyHtml, ctaLabel, ctaUrl, tone, "en");
    }

    public static EmailDocument of(String title,
                                   String preheader,
                                   String bodyHtml,
                                   String ctaLabel,
                                   String ctaUrl,
                                   EmailTone tone) {
        return new EmailDocument(title, preheader, null, bodyHtml, ctaLabel, ctaUrl, tone);
    }

    public static EmailDocument guest(String title,
                                      String preheader,
                                      String bodyHtml,
                                      String ctaLabel,
                                      String ctaUrl,
                                      String language) {
        return new EmailDocument(title, preheader, null, bodyHtml, ctaLabel, ctaUrl, EmailTone.GUEST, language);
    }

    private static String sanitizeLanguage(String language) {
        if (language == null) {
            return "en";
        }
        String trimmed = language.trim();
        if (trimmed.matches("(?i)[a-z]{2}(-[a-z]{2})?")) {
            return trimmed;
        }
        return "en";
    }
}
