package com.mesaro.integration;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mesaro.email.ReservationConfirmationEmailSender;
import com.mesaro.email.ReservationEmailData;
import com.mesaro.outbox.OutboxWorker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

@SpringBootTest
@ActiveProfiles("test")
class OutboxWorkerIntegrationTest extends IntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OutboxWorker outboxWorker;

    @MockitoBean
    private ReservationConfirmationEmailSender sender;

    private ListAppender<ILoggingEvent> logs;

    @BeforeEach
    void captureLogs() {
        reset(sender);
        logs = new ListAppender<>();
        logs.start();
        ((Logger) LoggerFactory.getLogger(OutboxWorker.class)).addAppender(logs);
    }

    @AfterEach
    void detachLogs() {
        ((Logger) LoggerFactory.getLogger(OutboxWorker.class)).detachAppender(logs);
    }

    @Test
    void failureWaitsMinutesAndIsNotPickedUpAgainImmediately() throws Exception {
        UUID id = insert("ReservationConfirmed", payload(), null);
        doThrow(new RuntimeException("smtp down")).when(sender).send(any());
        Instant before = Instant.now();

        outboxWorker.processBatch();

        verify(sender).send(any());
        assertThat(attempts(id)).isEqualTo(1);
        assertThat(processedAt(id)).isNull();
        Duration firstDelay = Duration.between(before, nextAttemptAt(id));
        assertThat(firstDelay).isBetween(Duration.ofSeconds(45), Duration.ofSeconds(90));
        assertThat(messages(Level.ERROR)).noneMatch(message -> message.contains("OUTBOX_DEAD_LETTER"));

        outboxWorker.processBatch();

        verify(sender).send(any());
        assertThat(attempts(id)).isEqualTo(1);

        jdbcTemplate.update(
                "UPDATE outbox_event SET next_attempt_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().minusSeconds(1)),
                id
        );
        Instant beforeSecond = Instant.now();
        outboxWorker.processBatch();

        assertThat(attempts(id)).isEqualTo(2);
        assertThat(processedAt(id)).isNull();
        Duration secondDelay = Duration.between(beforeSecond, nextAttemptAt(id));
        assertThat(secondDelay).isBetween(Duration.ofSeconds(90), Duration.ofSeconds(180));
        assertThat(secondDelay).isGreaterThan(firstDelay);
    }

    @Test
    void threeConsecutiveFailuresStayRetryable() throws Exception {
        UUID id = insert("ReservationConfirmed", payload(), null);
        doThrow(new RuntimeException("smtp down")).when(sender).send(any());

        for (int i = 0; i < 3; i++) {
            jdbcTemplate.update(
                    "UPDATE outbox_event SET next_attempt_at = ? WHERE id = ?",
                    Timestamp.from(Instant.now().minusSeconds(1)),
                    id
            );
            outboxWorker.processBatch();
        }

        assertThat(attempts(id)).isEqualTo(3);
        assertThat(processedAt(id)).isNull();
        assertThat(lastError(id)).doesNotContain("DEAD_LETTER");
        assertThat(messages(Level.ERROR)).noneMatch(message -> message.contains("OUTBOX_DEAD_LETTER"));
    }

    @Test
    void tenthFailureIsDeadLetteredAndNotSentAgain() throws Exception {
        UUID id = insert("ReservationConfirmed", payload(), null);
        jdbcTemplate.update("UPDATE outbox_event SET attempts = 9 WHERE id = ?", id);
        doThrow(new RuntimeException("smtp down")).when(sender).send(any());

        outboxWorker.processBatch();

        assertThat(attempts(id)).isEqualTo(10);
        assertThat(processedAt(id)).isNotNull();
        assertThat(nextAttemptAt(id)).isNull();
        assertThat(lastError(id)).startsWith("DEAD_LETTER:").contains("smtp down");
        assertThat(messages(Level.ERROR))
                .anyMatch(message -> message.contains("OUTBOX_DEAD_LETTER")
                        && message.contains(id.toString())
                        && message.contains("attempts=10"));

        outboxWorker.processBatch();

        verify(sender).send(any());
    }

    @Test
    void missingGuestEmailIsDeadLetteredWithoutARetryDelay() {
        UUID id = insert("ReservationConfirmed", "{}", null);

        outboxWorker.processBatch();

        verify(sender, never()).send(any());
        assertThat(attempts(id)).isEqualTo(1);
        assertThat(processedAt(id)).isNotNull();
        assertThat(lastError(id)).startsWith("DEAD_LETTER:");
        assertThat(messages(Level.ERROR))
                .anyMatch(message -> message.contains("OUTBOX_DEAD_LETTER") && message.contains("permanent=true"));
    }

    @Test
    void unknownEventTypeIsWarnedAndMarkedProcessed() {
        UUID id = insert("HoldExpired", "{}", null);

        outboxWorker.processBatch();

        verify(sender, never()).send(any());
        assertThat(processedAt(id)).isNotNull();
        assertThat(attempts(id)).isZero();
        assertThat(messages(Level.WARN))
                .anyMatch(message -> message.contains("OUTBOX_UNKNOWN_EVENT")
                        && message.contains("eventType=HoldExpired")
                        && message.contains(id.toString()));
    }

    @Test
    void rowWithAFutureNextAttemptIsLeftAlone() throws Exception {
        UUID waiting = insert("ReservationConfirmed", payload(), Instant.now().plus(Duration.ofHours(2)));
        UUID due = insert("ReservationConfirmed", payload(), Instant.now().minusSeconds(5));

        outboxWorker.processBatch();

        verify(sender).send(any());
        assertThat(processedAt(waiting)).isNull();
        assertThat(processedAt(due)).isNotNull();
        assertThat(sentCount()).isEqualTo(1);
    }

    @Test
    void concurrentWorkersSendADueEventOnce() throws Exception {
        UUID id = insert("ReservationConfirmed", payload(), null);
        AtomicInteger sends = new AtomicInteger();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        doAnswer(invocation -> {
            sends.incrementAndGet();
            entered.countDown();
            if (!release.await(15, TimeUnit.SECONDS)) {
                throw new IllegalStateException("sender release timed out");
            }
            return null;
        }).when(sender).send(any());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = pool.submit(outboxWorker::processBatch);
            Future<?> second = pool.submit(outboxWorker::processBatch);

            assertThat(entered.await(15, TimeUnit.SECONDS)).isTrue();
            assertThat(waitUntil(first, second)).isTrue();
            assertThat(sends.get()).isEqualTo(1);

            release.countDown();
            first.get(15, TimeUnit.SECONDS);
            second.get(15, TimeUnit.SECONDS);
        } finally {
            release.countDown();
            pool.shutdownNow();
        }

        assertThat(processedAt(id)).isNotNull();
        assertThat(sentCount()).isEqualTo(1);
        assertThat(sends.get()).isEqualTo(1);
    }

    private boolean waitUntil(Future<?> first, Future<?> second) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
            if (first.isDone() || second.isDone()) {
                return true;
            }
            Thread.sleep(20);
        }
        return false;
    }

    private UUID insert(String eventType, String payload, Instant nextAttemptAt) {
        return jdbcTemplate.queryForObject(
                """
                INSERT INTO outbox_event(aggregate_type, aggregate_id, event_type, payload, dedup_key, next_attempt_at)
                VALUES ('RESERVATION', 42, ?, CAST(? AS jsonb), ?, ?)
                RETURNING id
                """,
                (rs, rowNum) -> rs.getObject("id", UUID.class),
                eventType,
                payload,
                UUID.randomUUID().toString(),
                nextAttemptAt == null ? null : Timestamp.from(nextAttemptAt)
        );
    }

    private String payload() throws Exception {
        Instant start = Instant.parse("2026-06-01T12:00:00Z");
        return objectMapper.writeValueAsString(new ReservationEmailData(
                "RES-1",
                "Ada Lovelace",
                "ada@example.com",
                2,
                start,
                start.plusSeconds(7200),
                "UTC",
                "Demo Bistro",
                "demo",
                List.of("T1"),
                "cancel-token",
                null
        ));
    }

    private int attempts(UUID id) {
        Integer attempts = jdbcTemplate.queryForObject(
                "SELECT attempts FROM outbox_event WHERE id = ?",
                Integer.class,
                id
        );
        return attempts == null ? 0 : attempts;
    }

    private Timestamp processedAt(UUID id) {
        return jdbcTemplate.queryForObject(
                "SELECT processed_at FROM outbox_event WHERE id = ?",
                Timestamp.class,
                id
        );
    }

    private Instant nextAttemptAt(UUID id) {
        Timestamp timestamp = jdbcTemplate.queryForObject(
                "SELECT next_attempt_at FROM outbox_event WHERE id = ?",
                Timestamp.class,
                id
        );
        return timestamp == null ? null : timestamp.toInstant();
    }

    private String lastError(UUID id) {
        return jdbcTemplate.queryForObject(
                "SELECT last_error FROM outbox_event WHERE id = ?",
                String.class,
                id
        );
    }

    private int sentCount() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM email_send_log WHERE status = 'SENT' AND email_type = 'RESERVATION_CONFIRMATION'",
                Integer.class
        );
        return count == null ? 0 : count;
    }

    private List<String> messages(Level level) {
        return logs.list.stream()
                .filter(event -> event.getLevel().equals(level))
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
    }
}
