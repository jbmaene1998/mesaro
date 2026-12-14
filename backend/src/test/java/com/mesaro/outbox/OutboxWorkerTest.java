package com.mesaro.outbox;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.mesaro.email.EmailSendException;
import com.mesaro.email.EmailSendLogService;
import com.mesaro.email.ReservationConfirmationEmailSender;
import com.mesaro.email.ReservationEmailData;
import com.mesaro.email.layout.BillingPaymentEmailComposer;
import com.mesaro.infra.EmailService;
import com.mesaro.support.SupportRequestHandler;
import com.mesaro.support.SupportRequestPayload;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxWorkerTest {

    private static final Instant NOW = Instant.parse("2026-06-01T12:00:00Z");

    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private ReservationConfirmationEmailSender sender;
    @Mock
    private EmailSendLogService emailSendLogService;
    @Mock
    private EmailService emailService;
    @Mock
    private SupportRequestHandler supportRequestHandler;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    private final OutboxRetryPolicy retryPolicy = new OutboxRetryPolicy(
            OutboxRetryPolicy.DEFAULT_MAX_ATTEMPTS,
            OutboxRetryPolicy.DEFAULT_INITIAL_DELAY,
            OutboxRetryPolicy.DEFAULT_MULTIPLIER,
            OutboxRetryPolicy.DEFAULT_MAX_DELAY,
            OutboxRetryPolicy.DEFAULT_JITTER_RATIO
    );
    private final AtomicReference<String> claimedSql = new AtomicReference<>();
    private final AtomicReference<List<OutboxWorker.OutboxRow>> nextRows = new AtomicReference<>(List.of());

    private OutboxWorker worker;
    private ListAppender<ILoggingEvent> logs;
    private ReservationEmailData emailData;

    @BeforeEach
    void setUp() {
        worker = new OutboxWorker(
                jdbcTemplate,
                objectMapper,
                sender,
                emailSendLogService,
                emailService,
                supportRequestHandler,
                meterRegistry,
                retryPolicy,
                new ImmediateTransactionManager(),
                Clock.fixed(NOW, ZoneOffset.UTC),
                fixedRandom(0.5)
        );
        logs = new ListAppender<>();
        logs.start();
        ((Logger) LoggerFactory.getLogger(OutboxWorker.class)).addAppender(logs);

        emailData = new ReservationEmailData(
                "RES-1",
                "Ada Lovelace",
                "ada@example.com",
                2,
                NOW,
                NOW.plusSeconds(7200),
                "UTC",
                "Demo Bistro",
                "demo",
                List.of("T1"),
                "cancel-token"
        );
        when(jdbcTemplate.query(anyString(), ArgumentMatchers.<RowMapper<OutboxWorker.OutboxRow>>any(), any()))
                .thenAnswer(invocation -> {
                    claimedSql.set(invocation.getArgument(0));
                    List<OutboxWorker.OutboxRow> rows = nextRows.get();
                    nextRows.set(List.of());
                    return rows;
                });
    }

    @AfterEach
    void detachLogs() {
        ((Logger) LoggerFactory.getLogger(OutboxWorker.class)).detachAppender(logs);
    }

    @Test
    void claimSqlLocksDueRowsSoASecondWorkerSkipsThem() {
        nextRows.set(List.of());

        worker.processBatch();

        assertThat(claimedSql.get()).contains("FOR UPDATE SKIP LOCKED");
        assertThat(claimedSql.get()).contains("next_attempt_at IS NULL OR next_attempt_at <= ?");
        assertThat(claimedSql.get()).contains("processed_at IS NULL");
        assertThat(claimedSql.get()).contains("LIMIT 1");
    }

    @Test
    void mailOutageSchedulesTheNextAttemptInsteadOfDeadLettering() throws Exception {
        UUID id = UUID.randomUUID();
        nextRows.set(List.of(row(id, "ReservationConfirmed", payload(emailData), 0)));
        doThrow(new EmailSendException("smtp down")).when(sender).send(any());

        worker.processBatch();

        verify(jdbcTemplate).update(
                org.mockito.ArgumentMatchers.contains("next_attempt_at = ?"),
                eq(1),
                eq("smtp down"),
                eq(Timestamp.from(NOW.plus(java.time.Duration.ofMinutes(1)))),
                eq(id)
        );
        verify(jdbcTemplate, never()).update(
                org.mockito.ArgumentMatchers.contains("processed_at = ?"),
                any(),
                any(),
                any(),
                any()
        );
        assertThat(messages(Level.ERROR)).noneMatch(message -> message.contains("OUTBOX_DEAD_LETTER"));
        assertThat(meterRegistry.find("mesaro.outbox.dead_letters").counters()).isEmpty();
    }

    @Test
    void threeFailuresDoNotDeadLetter() throws Exception {
        doThrow(new EmailSendException("smtp down")).when(sender).send(any());
        String payload = payload(emailData);

        workerProcess(row(UUID.randomUUID(), "ReservationConfirmed", payload, 0));
        workerProcess(row(UUID.randomUUID(), "ReservationConfirmed", payload, 1));
        workerProcess(row(UUID.randomUUID(), "ReservationConfirmed", payload, 2));

        assertThat(messages(Level.ERROR)).noneMatch(message -> message.contains("OUTBOX_DEAD_LETTER"));
        assertThat(meterRegistry.find("mesaro.outbox.dead_letters").counters()).isEmpty();
    }

    @Test
    void tenthFailureIsDeadLetteredWithAnOperatorLog() throws Exception {
        UUID id = UUID.randomUUID();
        nextRows.set(List.of(row(id, "ReservationConfirmed", payload(emailData), 9)));
        doThrow(new EmailSendException("smtp down")).when(sender).send(any());

        worker.processBatch();

        verify(jdbcTemplate).update(
                org.mockito.ArgumentMatchers.contains("next_attempt_at = NULL"),
                eq(10),
                eq("DEAD_LETTER: smtp down"),
                eq(Timestamp.from(NOW)),
                eq(id)
        );
        assertThat(messages(Level.ERROR))
                .anyMatch(message -> message.contains("OUTBOX_DEAD_LETTER")
                        && message.contains(id.toString())
                        && message.contains("eventType=ReservationConfirmed")
                        && message.contains("attempts=10")
                        && message.contains("permanent=false")
                        && message.contains("smtp down"));
        assertThat(meterRegistry.counter("mesaro.outbox.dead_letters", "event_type", "ReservationConfirmed").count())
                .isEqualTo(1.0d);
    }

    @Test
    void missingGuestEmailIsDeadLetteredImmediately() throws Exception {
        UUID id = UUID.randomUUID();
        ReservationEmailData blankEmail = new ReservationEmailData(
                emailData.confirmationCode(),
                emailData.guestName(),
                "  ",
                emailData.partySize(),
                emailData.startAtUtc(),
                emailData.endAtUtc(),
                emailData.timezone(),
                emailData.restaurantName(),
                emailData.restaurantSlug(),
                emailData.tableLabels(),
                emailData.cancelToken()
        );
        nextRows.set(List.of(row(id, "ReservationConfirmed", payload(blankEmail), 0)));

        worker.processBatch();

        verify(sender, never()).send(any());
        assertThat(messages(Level.ERROR))
                .anyMatch(message -> message.contains("OUTBOX_DEAD_LETTER")
                        && message.contains("permanent=true")
                        && message.contains("missing guest email"));
    }

    @Test
    void unknownEventTypeIsMarkedProcessedAndWarned() {
        UUID id = UUID.randomUUID();
        nextRows.set(List.of(row(id, "HoldExpired", "{}", 0)));

        worker.processBatch();

        verify(sender, never()).send(any());
        verify(jdbcTemplate).update(
                org.mockito.ArgumentMatchers.contains("SET processed_at = ?"),
                eq(Timestamp.from(NOW)),
                eq(id)
        );
        assertThat(messages(Level.WARN))
                .anyMatch(message -> message.contains("OUTBOX_UNKNOWN_EVENT")
                        && message.contains("eventType=HoldExpired")
                        && message.contains(id.toString()));
        assertThat(messages(Level.ERROR)).noneMatch(message -> message.contains("OUTBOX_DEAD_LETTER"));
    }

    @Test
    void blankEventTypeIsNotDroppedSilently() {
        UUID id = UUID.randomUUID();
        nextRows.set(List.of(row(id, "  ", "{}", 0)));

        worker.processBatch();

        assertThat(messages(Level.WARN)).anyMatch(message -> message.contains("OUTBOX_UNKNOWN_EVENT"));
        verify(jdbcTemplate).update(
                org.mockito.ArgumentMatchers.contains("SET processed_at = ?"),
                eq(Timestamp.from(NOW)),
                eq(id)
        );
    }

    @Test
    void alreadySentConfirmationIsNotSentAgain() throws Exception {
        UUID id = UUID.randomUUID();
        nextRows.set(List.of(row(id, "ReservationConfirmed", payload(emailData), 2)));
        when(emailSendLogService.wasSent("RESERVATION_CONFIRMATION", "RESERVATION", 9L)).thenReturn(true);

        worker.processBatch();

        verify(sender, never()).send(any());
        verify(jdbcTemplate).update(
                org.mockito.ArgumentMatchers.contains("SET processed_at = ?"),
                eq(Timestamp.from(NOW)),
                eq(id)
        );
    }

    @Test
    void oneBatchDoesNotRetryTheSameFailureImmediately() throws Exception {
        nextRows.set(List.of(row(UUID.randomUUID(), "ReservationConfirmed", payload(emailData), 0)));
        AtomicInteger sends = new AtomicInteger();
        org.mockito.Mockito.doAnswer(invocation -> {
            sends.incrementAndGet();
            throw new EmailSendException("smtp down");
        }).when(sender).send(any());

        worker.processBatch();

        assertThat(sends.get()).isEqualTo(1);
    }

    @Test
    void supportRequestIsSentWithoutGuestReservationMail() throws Exception {
        UUID id = UUID.randomUUID();
        String payload = """
                {"subject":"Widget","category":"BOOKING","message":"The embed is blank.","restaurantId":4,"appVersion":"0.0.1-SNAPSHOT","accountUserId":8,"accountEmail":"owner@example.com"}
                """;
        nextRows.set(List.of(row(id, SupportRequestPayload.EVENT_TYPE, payload, 0)));

        worker.processBatch();

        verify(supportRequestHandler).handle(payload);
        verify(sender, never()).send(any());
        verify(jdbcTemplate).update(
                org.mockito.ArgumentMatchers.contains("SET processed_at = ?"),
                eq(Timestamp.from(NOW)),
                eq(id)
        );
    }

    @Test
    void billingPaymentFailedSendsThroughEmailService() {
        UUID id = UUID.randomUUID();
        nextRows.set(List.of(row(id, "BillingPaymentFailed", """
                {"toEmail":"owner@example.com","fullName":"Ada","kind":"PAST_DUE","graceDays":7}
                """, 0)));

        worker.processBatch();

        verify(emailService).sendBillingPaymentProblem(
                "owner@example.com",
                "Ada",
                BillingPaymentEmailComposer.KIND_PAST_DUE,
                7);
        verify(emailSendLogService).logSent(
                isNull(),
                eq("owner@example.com"),
                eq("BILLING_PAYMENT_FAILED"),
                eq("Your Mesaro payment failed"),
                eq("USER"),
                eq(9L)
        );
        verify(jdbcTemplate).update(
                org.mockito.ArgumentMatchers.contains("SET processed_at = ?"),
                eq(Timestamp.from(NOW)),
                eq(id)
        );
    }

    private void workerProcess(OutboxWorker.OutboxRow row) {
        nextRows.set(List.of(row));
        worker.processBatch();
    }

    private OutboxWorker.OutboxRow row(UUID id, String eventType, String payload, int attempts) {
        return new OutboxWorker.OutboxRow(id, "RESERVATION", 9L, eventType, payload, attempts);
    }

    private String payload(ReservationEmailData data) throws Exception {
        return objectMapper.writeValueAsString(data);
    }

    private List<String> messages(Level level) {
        return logs.list.stream()
                .filter(event -> event.getLevel().equals(level))
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
    }

    private static java.util.random.RandomGenerator fixedRandom(double sample) {
        return new java.util.Random() {
            @Override
            public double nextDouble() {
                return sample;
            }
        };
    }

    private static final class ImmediateTransactionManager implements PlatformTransactionManager {
        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            return new SimpleTransactionStatus();
        }

        @Override
        public void commit(TransactionStatus status) {
        }

        @Override
        public void rollback(TransactionStatus status) {
        }
    }
}
