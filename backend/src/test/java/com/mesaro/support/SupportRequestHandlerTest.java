package com.mesaro.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mesaro.config.AppProperties;
import com.mesaro.email.EmailSendLogService;
import com.mesaro.infra.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SupportRequestHandlerTest {

    @Mock private EmailService emailService;
    @Mock private EmailSendLogService emailSendLogService;

    private SupportRequestHandler handler;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties();
        properties.getSupport().setEmail("support@tsjap.com");
        handler = new SupportRequestHandler(new ObjectMapper(), emailService, emailSendLogService, properties);
    }

    @Test
    void sendsToConfiguredInboxWithRestaurantAndVersion() throws Exception {
        String payload = """
                {"subject":"VAT","category":"BILLING","message":"Where do I enter it?","restaurantId":3,"appVersion":"9.9.9","accountUserId":1,"accountEmail":"owner@example.com"}
                """;

        handler.handle(payload);

        verify(emailService).sendSupportRequest(
                "support@tsjap.com",
                "owner@example.com",
                "BILLING",
                "VAT",
                "Where do I enter it?",
                3L,
                "9.9.9"
        );
        verify(emailSendLogService).logSent(
                3L,
                "support@tsjap.com",
                "SUPPORT_REQUEST",
                "Mesaro support [BILLING] VAT",
                "SUPPORT",
                3L
        );
    }
}
