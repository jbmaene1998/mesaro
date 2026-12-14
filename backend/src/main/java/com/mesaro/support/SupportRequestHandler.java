package com.mesaro.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mesaro.config.AppProperties;
import com.mesaro.email.EmailSendLogService;
import com.mesaro.email.SupportRequestMail;
import com.mesaro.infra.EmailService;
import org.springframework.stereotype.Component;

@Component
public class SupportRequestHandler {

    private final ObjectMapper objectMapper;
    private final EmailService emailService;
    private final EmailSendLogService emailSendLogService;
    private final AppProperties appProperties;

    public SupportRequestHandler(ObjectMapper objectMapper,
                                 EmailService emailService,
                                 EmailSendLogService emailSendLogService,
                                 AppProperties appProperties) {
        this.objectMapper = objectMapper;
        this.emailService = emailService;
        this.emailSendLogService = emailSendLogService;
        this.appProperties = appProperties;
    }

    public void handle(String payloadJson) throws Exception {
        SupportRequestPayload payload = objectMapper.readValue(payloadJson, SupportRequestPayload.class);
        if (payload == null || payload.accountEmail() == null || payload.accountEmail().isBlank()) {
            throw new IllegalArgumentException("Support request payload missing account email");
        }
        String toEmail = requireSupportEmail();
        String subject = SupportRequestMail.subject(payload.category(), payload.subject());
        try {
            emailService.sendSupportRequest(
                    toEmail,
                    payload.accountEmail(),
                    payload.category(),
                    payload.subject(),
                    payload.message(),
                    payload.restaurantId(),
                    payload.appVersion()
            );
            emailSendLogService.logSent(
                    payload.restaurantId(),
                    toEmail,
                    "SUPPORT_REQUEST",
                    subject,
                    "SUPPORT",
                    payload.restaurantId()
            );
        } catch (Exception ex) {
            emailSendLogService.logFailed(
                    payload.restaurantId(),
                    toEmail,
                    "SUPPORT_REQUEST",
                    subject,
                    "SUPPORT",
                    payload.restaurantId(),
                    ex.getMessage()
            );
            throw ex;
        }
    }

    private String requireSupportEmail() {
        String configured = appProperties.getSupport().getEmail();
        if (configured == null || configured.isBlank()) {
            throw new IllegalStateException("SUPPORT_EMAIL is not configured");
        }
        return configured.trim();
    }
}
