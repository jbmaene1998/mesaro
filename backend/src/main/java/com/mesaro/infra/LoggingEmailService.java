package com.mesaro.infra;

import com.mesaro.email.layout.EmailDocument;
import com.mesaro.security.RestaurantRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

/**
 * Email service implementation that logs emails instead of sending them.
 * Used when email sending is disabled. The log line is the template name and
 * a local message id. Addresses, names, and bodies are not written.
 */
@Service
@ConditionalOnProperty(name = "app.email.provider", havingValue = "log", matchIfMissing = true)
public class LoggingEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailService.class);

    private final EmailDispatchLog emailLog;

    public LoggingEmailService(Environment environment) {
        this.emailLog = new EmailDispatchLog(log, environment);
    }

    @Override
    public void sendTrialEndingReminder(String email, String fullName, Instant trialEndsAt) {
        record("trial-ending-reminder");
    }

    @Override
    public void sendBillingPaymentProblem(String email, String fullName, String kind, int graceDays) {
        record("billing-payment-problem");
    }

    @Override
    public void sendStaffInvite(String email, String restaurantName, RestaurantRole role, String inviteToken) {
        record("staff-invite");
    }

    @Override
    public void sendPasswordReset(String email, String resetToken) {
        record("password-reset");
    }

    @Override
    public void sendEmailVerification(String email, String fullName, String verificationToken) {
        record("email-verification");
    }

    @Override
    public void sendPasswordChangedNotice(String email) {
        record("password-changed");
    }

    @Override
    public void sendWelcomeEmail(String email, String fullName) {
        record("welcome");
    }

    @Override
    public void sendAccountDeletionNoticeToOwner(String ownerEmail, String removedUserEmail, String restaurantName) {
        record("account-deletion-notice");
    }

    @Override
    public void sendStaffRemovalNotice(String removedUserEmail, String restaurantName) {
        record("staff-removal");
    }

    @Override
    public void sendReservationConfirmation(String toEmail,
                                            String subject,
                                            String plainBody,
                                            EmailDocument document,
                                            byte[] icsAttachmentBytes) {
        record("reservation-confirmation");
    }

    @Override
    public void sendReservationReminder(String toEmail,
                                        String subject,
                                        String plainBody,
                                        EmailDocument document) {
        record("reservation-reminder");
    }

    @Override
    public void sendReservationCancelled(String toEmail,
                                         String guestName,
                                         String restaurantName,
                                         String restaurantSlug,
                                         String confirmationCode,
                                         String cancelledBy) {
        record("reservation-cancelled");
    }

    @Override
    public void sendReservationUpdated(String toEmail,
                                       String guestName,
                                       String restaurantName,
                                       String restaurantSlug,
                                       String confirmationCode) {
        record("reservation-updated");
    }

    @Override
    public void sendContactFormSubmission(String toEmail,
                                          String senderName,
                                          String senderEmail,
                                          String message,
                                          String restaurantName) {
        record("contact-form");
    }

    @Override
    public void sendSupportRequest(String toEmail,
                                   String replyToEmail,
                                   String category,
                                   String subject,
                                   String message,
                                   long restaurantId,
                                   String appVersion) {
        record("support-request");
    }

    private void record(String template) {
        emailLog.sent(template, "log-" + UUID.randomUUID());
    }
}
