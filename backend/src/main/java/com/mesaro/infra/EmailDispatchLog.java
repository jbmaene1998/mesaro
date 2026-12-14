package com.mesaro.infra;

import org.slf4j.Logger;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/**
 * The only application log line for a sent or failed email.
 * Outside the {@code dev} profile this is the template name and message id.
 * {@code dev} uses that same line, so a body, address, or name is never written.
 */
public final class EmailDispatchLog {

    public static final String MESSAGE_ID_NONE = "none";

    private final Logger log;
    private final boolean devProfile;

    public EmailDispatchLog(Logger log, Environment environment) {
        this.log = log;
        this.devProfile = environment != null && environment.acceptsProfiles(Profiles.of("dev"));
    }

    public boolean isDevProfile() {
        return devProfile;
    }

    public void sent(String template, String messageId) {
        log.info("email sent template={} messageId={}", template, normalize(messageId));
    }

    public void failed(String template, String messageId) {
        log.warn("email failed template={} messageId={}", template, normalize(messageId));
    }

    private static String normalize(String messageId) {
        if (messageId == null || messageId.isBlank()) {
            return MESSAGE_ID_NONE;
        }
        return messageId.trim();
    }
}
