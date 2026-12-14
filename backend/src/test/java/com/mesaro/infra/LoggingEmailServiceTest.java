package com.mesaro.infra;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.mesaro.email.layout.EmailDocument;
import com.mesaro.email.layout.EmailTone;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LoggingEmailServiceTest {

    private Logger logger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() {
        logger = (Logger) LoggerFactory.getLogger(LoggingEmailService.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(appender);
    }

    @Test
    void outsideDevProfile_logsTemplateAndMessageIdWithoutRecipientOrBody() {
        Environment environment = mock(Environment.class);
        when(environment.acceptsProfiles(any(Profiles.class))).thenReturn(false);
        LoggingEmailService service = new LoggingEmailService(environment);

        service.sendWelcomeEmail("ada@example.com", "Ada Lovelace");
        service.sendBillingPaymentProblem("owner@example.com", "Ada Lovelace", "PAST_DUE", 7);
        service.sendReservationConfirmation(
                "guest@example.com",
                "Reservation Confirmed - Ada Lovelace",
                "SECRET-BODY-do-not-log",
                EmailDocument.of("Guest note", "preheader", "<p>SECRET-BODY-do-not-log</p>", null, null, EmailTone.GUEST),
                "secret-ics".getBytes()
        );

        assertThat(appender.list).hasSize(3);
        String joined = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (left, right) -> left + "\n" + right);
        assertThat(joined).contains("template=welcome");
        assertThat(joined).contains("template=billing-payment-problem");
        assertThat(joined).contains("template=reservation-confirmation");
        assertThat(joined).contains("messageId=log-");
        assertThat(joined).doesNotContain("ada@example.com");
        assertThat(joined).doesNotContain("owner@example.com");
        assertThat(joined).doesNotContain("guest@example.com");
        assertThat(joined).doesNotContain("Ada Lovelace");
        assertThat(joined).doesNotContain("SECRET-BODY");
        assertThat(joined).doesNotContain("Reservation Confirmed");
        assertThat(joined).doesNotContain("secret-ics");
    }
}
