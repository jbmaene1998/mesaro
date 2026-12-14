package com.mesaro.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mesaro.billing.BillingPaymentProblemEmail;
import com.mesaro.email.EmailSendLogService;
import com.mesaro.email.ReservationConfirmationEmailSender;
import com.mesaro.email.ReservationEmailData;
import com.mesaro.email.layout.BillingPaymentEmailComposer;
import com.mesaro.infra.EmailService;
import com.mesaro.support.SupportRequestHandler;
import com.mesaro.support.SupportRequestPayload;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.random.RandomGenerator;

/**
 * Delivers outbox rows. Each row is locked with {@code FOR UPDATE SKIP LOCKED} for the
 * whole send, so a second worker cannot claim it and send the same mail. Failures are
 * scheduled on {@code next_attempt_at} with exponential backoff and then dead-lettered.
 */
@Component
public class OutboxWorker {

    private static final Logger log = LoggerFactory.getLogger(OutboxWorker.class);
    static final int BATCH_SIZE = 10;
    private static final int ERROR_MESSAGE_LIMIT = 2000;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final ReservationConfirmationEmailSender reservationConfirmationEmailSender;
    private final EmailSendLogService emailSendLogService;
    private final EmailService emailService;
    private final SupportRequestHandler supportRequestHandler;
    private final MeterRegistry meterRegistry;
    private final OutboxRetryPolicy retryPolicy;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final RandomGenerator random;

    @Autowired
    public OutboxWorker(JdbcTemplate jdbcTemplate,
                        ObjectMapper objectMapper,
                        ReservationConfirmationEmailSender reservationConfirmationEmailSender,
                        EmailSendLogService emailSendLogService,
                        EmailService emailService,
                        SupportRequestHandler supportRequestHandler,
                        MeterRegistry meterRegistry,
                        OutboxRetryPolicy retryPolicy,
                        PlatformTransactionManager transactionManager) {
        this(jdbcTemplate,
                objectMapper,
                reservationConfirmationEmailSender,
                emailSendLogService,
                emailService,
                supportRequestHandler,
                meterRegistry,
                retryPolicy,
                transactionManager,
                Clock.systemUTC(),
                new Random());
    }

    OutboxWorker(JdbcTemplate jdbcTemplate,
                 ObjectMapper objectMapper,
                 ReservationConfirmationEmailSender reservationConfirmationEmailSender,
                 EmailSendLogService emailSendLogService,
                 EmailService emailService,
                 SupportRequestHandler supportRequestHandler,
                 MeterRegistry meterRegistry,
                 OutboxRetryPolicy retryPolicy,
                 PlatformTransactionManager transactionManager,
                 Clock clock,
                 RandomGenerator random) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.reservationConfirmationEmailSender = reservationConfirmationEmailSender;
        this.emailSendLogService = emailSendLogService;
        this.emailService = emailService;
        this.supportRequestHandler = supportRequestHandler;
        this.meterRegistry = meterRegistry;
        this.retryPolicy = retryPolicy;
        this.clock = clock;
        this.random = random;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Scheduled(fixedDelayString = "${app.outbox.interval-ms:5000}")
    public void processBatch() {
        for (int i = 0; i < BATCH_SIZE; i++) {
            try {
                Boolean worked = transactionTemplate.execute(status -> processOne());
                if (worked == null || !worked) {
                    return;
                }
            } catch (RuntimeException ex) {
                log.error("OUTBOX_BATCH_FAILED stopped this batch: {}", ex.getMessage());
                return;
            }
        }
    }

    /**
     * Locks one due row, handles it, and commits before the next row. The row lock is held
     * through the send so overlapping workers skip it.
     */
    private boolean processOne() {
        Instant now = clock.instant();
        List<OutboxRow> rows = lockDue(now);
        if (rows.isEmpty()) {
            return false;
        }
        OutboxRow row = rows.get(0);
        try {
            dispatch(row);
            markProcessed(row, now);
        } catch (Exception ex) {
            recordFailure(row, ex, now);
        }
        return true;
    }

    private List<OutboxRow> lockDue(Instant now) {
        return jdbcTemplate.query(
                """
                SELECT id, aggregate_type, aggregate_id, event_type, payload::text AS payload, attempts
                FROM outbox_event
                WHERE processed_at IS NULL
                  AND (next_attempt_at IS NULL OR next_attempt_at <= ?)
                ORDER BY created_at
                FOR UPDATE SKIP LOCKED
                LIMIT 1
                """,
                (rs, rowNum) -> new OutboxRow(
                        rs.getObject("id", UUID.class),
                        rs.getString("aggregate_type"),
                        rs.getLong("aggregate_id"),
                        rs.getString("event_type"),
                        rs.getString("payload"),
                        rs.getInt("attempts")
                ),
                Timestamp.from(now)
        );
    }

    private void markProcessed(OutboxRow row, Instant now) {
        jdbcTemplate.update(
                """
                UPDATE outbox_event
                SET processed_at = ?, last_error = NULL
                WHERE id = ? AND processed_at IS NULL
                """,
                Timestamp.from(now),
                row.id()
        );
    }

    private void recordFailure(OutboxRow row, Exception ex, Instant now) {
        int nextAttempts = row.attempts() + 1;
        String message = messageOf(ex);
        boolean permanent = isPermanent(ex);
        if (permanent || retryPolicy.exhausted(nextAttempts)) {
            deadLetter(row, nextAttempts, message, permanent, now);
            return;
        }
        Instant nextAttemptAt = now.plus(retryPolicy.delayAfterFailure(nextAttempts, random));
        jdbcTemplate.update(
                """
                UPDATE outbox_event
                SET attempts = ?, last_error = ?, next_attempt_at = ?
                WHERE id = ? AND processed_at IS NULL
                """,
                nextAttempts,
                message,
                Timestamp.from(nextAttemptAt),
                row.id()
        );
        log.warn("Outbox event {} type={} failed attempt {} of {}; next attempt at {}. Error: {}",
                row.id(), row.eventType(), nextAttempts, retryPolicy.maxAttempts(), nextAttemptAt, message);
    }

    private void deadLetter(OutboxRow row, int attempts, String message, boolean permanent, Instant now) {
        jdbcTemplate.update(
                """
                UPDATE outbox_event
                SET attempts = ?, last_error = ?, processed_at = ?, next_attempt_at = NULL
                WHERE id = ? AND processed_at IS NULL
                """,
                attempts,
                "DEAD_LETTER: " + message,
                Timestamp.from(now),
                row.id()
        );
        log.error(
                "OUTBOX_DEAD_LETTER eventId={} eventType={} aggregateType={} aggregateId={} attempts={} maxAttempts={} permanent={} error={}",
                row.id(),
                row.eventType(),
                row.aggregateType(),
                row.aggregateId(),
                attempts,
                retryPolicy.maxAttempts(),
                permanent,
                message
        );
        meterRegistry.counter(
                "mesaro.outbox.dead_letters",
                "event_type",
                row.eventType() == null || row.eventType().isBlank() ? "unknown" : row.eventType()
        ).increment();
    }

    private void dispatch(OutboxRow row) throws Exception {
        if (row.eventType() == null || row.eventType().isBlank()) {
            log.warn(
                    "OUTBOX_UNKNOWN_EVENT eventId={} eventType={} aggregateType={} aggregateId={} has no handler and will be marked processed",
                    row.id(), row.eventType(), row.aggregateType(), row.aggregateId()
            );
            return;
        }
        JsonNode payload = objectMapper.readTree(row.payload());
        switch (row.eventType()) {
            case "ReservationConfirmed" -> handleReservationConfirmed(row, payload);
            case BillingPaymentProblemEmail.EVENT_TYPE -> handleBillingPaymentFailed(row, payload);
            case SupportRequestPayload.EVENT_TYPE -> supportRequestHandler.handle(row.payload());
            default -> log.warn(
                    "OUTBOX_UNKNOWN_EVENT eventId={} eventType={} aggregateType={} aggregateId={} has no handler and will be marked processed",
                    row.id(), row.eventType(), row.aggregateType(), row.aggregateId()
            );
        }
    }

    private void handleBillingPaymentFailed(OutboxRow row, JsonNode payload) throws Exception {
        BillingPaymentProblemEmail email = objectMapper.treeToValue(payload, BillingPaymentProblemEmail.class);
        if (email == null || email.toEmail() == null || email.toEmail().isBlank()) {
            throw new IllegalArgumentException("BillingPaymentFailed payload missing owner email");
        }
        String subject = BillingPaymentEmailComposer.subjectFor(email.kind());
        try {
            emailService.sendBillingPaymentProblem(email.toEmail(), email.fullName(), email.kind(), email.graceDays());
            emailSendLogService.logSent(
                    null,
                    email.toEmail(),
                    "BILLING_PAYMENT_FAILED",
                    subject,
                    "USER",
                    row.aggregateId()
            );
        } catch (Exception ex) {
            emailSendLogService.logFailed(
                    null,
                    email.toEmail(),
                    "BILLING_PAYMENT_FAILED",
                    subject,
                    "USER",
                    row.aggregateId(),
                    ex.getMessage()
            );
            throw ex;
        }
    }

    private void handleReservationConfirmed(OutboxRow row, JsonNode payload) throws Exception {
        ReservationEmailData emailData = objectMapper.treeToValue(payload, ReservationEmailData.class);
        if (emailData == null || emailData.guestEmail() == null || emailData.guestEmail().isBlank()) {
            throw new IllegalArgumentException("ReservationConfirmed payload missing guest email");
        }

        if (emailSendLogService.wasSent("RESERVATION_CONFIRMATION", "RESERVATION", row.aggregateId())) {
            return;
        }

        String subject = "Reservation Confirmed - " + emailData.restaurantName() + " (" + emailData.confirmationCode() + ")";
        try {
            reservationConfirmationEmailSender.send(emailData);
            emailSendLogService.logSent(
                    null,
                    emailData.guestEmail(),
                    "RESERVATION_CONFIRMATION",
                    subject,
                    "RESERVATION",
                    row.aggregateId()
            );
        } catch (Exception ex) {
            emailSendLogService.logFailed(
                    null,
                    emailData.guestEmail(),
                    "RESERVATION_CONFIRMATION",
                    subject,
                    "RESERVATION",
                    row.aggregateId(),
                    ex.getMessage()
            );
            throw ex;
        }
    }

    private static boolean isPermanent(Throwable error) {
        Throwable current = error;
        for (int depth = 0; depth < 8 && current != null; depth++) {
            if (current instanceof IllegalArgumentException || current instanceof JsonProcessingException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static String messageOf(Throwable error) {
        String message = error.getMessage();
        if (message == null || message.isBlank()) {
            message = error.getClass().getSimpleName();
        }
        message = message.replace('\r', ' ').replace('\n', ' ').trim();
        if (message.length() > ERROR_MESSAGE_LIMIT) {
            return message.substring(0, ERROR_MESSAGE_LIMIT);
        }
        return message;
    }

    record OutboxRow(UUID id, String aggregateType, Long aggregateId, String eventType, String payload, int attempts) {
    }
}
