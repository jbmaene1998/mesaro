package com.mesaro.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mesaro.email.EmailSendLogService;
import com.mesaro.email.ReservationConfirmationEmailSender;
import com.mesaro.email.layout.BillingPaymentEmailComposer;
import com.mesaro.infra.EmailService;
import com.mesaro.support.SupportRequestHandler;
import com.mesaro.support.SupportRequestPayload;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OutboxWorkerTest {

    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private ReservationConfirmationEmailSender reservationConfirmationEmailSender;
    @Mock private EmailSendLogService emailSendLogService;
    @Mock private EmailService emailService;
    @Mock private SupportRequestHandler supportRequestHandler;
    @Mock private MeterRegistry meterRegistry;

    private OutboxWorker worker;

    @BeforeEach
    void setUp() {
        worker = new OutboxWorker(
                jdbcTemplate,
                new ObjectMapper(),
                reservationConfirmationEmailSender,
                emailSendLogService,
                emailService,
                supportRequestHandler,
                meterRegistry);
    }

    @Test
    void dispatchBillingPaymentFailed_sendsThroughEmailService() {
        String payload = """
                {"toEmail":"owner@example.com","fullName":"Ada","kind":"PAST_DUE","graceDays":7}
                """;

        worker.dispatch(new OutboxWorker.OutboxRow(
                UUID.randomUUID(),
                "BILLING",
                9L,
                "BillingPaymentFailed",
                payload,
                0));

        verify(emailService).sendBillingPaymentProblem(
                "owner@example.com",
                "Ada",
                BillingPaymentEmailComposer.KIND_PAST_DUE,
                7);
        verify(emailSendLogService).logSent(
                null,
                "owner@example.com",
                "BILLING_PAYMENT_FAILED",
                "Your Mesaro payment failed",
                "USER",
                9L);
    }

    @Test
    void dispatchSupportRequested_delegatesWithoutGuestEmailSender() throws Exception {
        String payload = """
                {"subject":"Widget","category":"BOOKING","message":"The embed is blank.","restaurantId":4,"appVersion":"0.0.1-SNAPSHOT","accountUserId":8,"accountEmail":"owner@example.com"}
                """;

        worker.dispatch(new OutboxWorker.OutboxRow(
                UUID.randomUUID(),
                "SUPPORT",
                4L,
                SupportRequestPayload.EVENT_TYPE,
                payload,
                0));

        verify(supportRequestHandler).handle(payload);
        org.mockito.Mockito.verifyNoInteractions(reservationConfirmationEmailSender);
    }
}
