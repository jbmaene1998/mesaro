package com.mesaro.gdpr;

import com.mesaro.audit.AuditService;
import com.mesaro.config.AppProperties;
import com.mesaro.reservation.ReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GdprRetentionServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private AuditService auditService;

    private AppProperties appProperties;
    private GdprRetentionService gdprRetentionService;

    @BeforeEach
    void setUp() {
        appProperties = new AppProperties();
        appProperties.getGdpr().setRetentionEnabled(true);
        appProperties.getGdpr().setReservationPiiRetentionDays(365);
        appProperties.getGdpr().setEmailLogRetentionDays(365);
        appProperties.getGdpr().setAuditLogRetentionDays(365);
        gdprRetentionService = new GdprRetentionService(
                appProperties, reservationRepository, jdbcTemplate, auditService);
    }

    @Test
    void enforceRetentionPolicies_deletesEmailAndAuditLogs_andAnonymizesReservations() {
        when(reservationRepository.anonymizePersonalDataBefore(any(Instant.class))).thenReturn(3);
        when(jdbcTemplate.update(anyString())).thenReturn(1);
        when(jdbcTemplate.update(anyString(), any(Timestamp.class))).thenReturn(2, 4);

        gdprRetentionService.enforceRetentionPolicies();

        verify(reservationRepository).anonymizePersonalDataBefore(any(Instant.class));
        verify(jdbcTemplate).update(eq("DELETE FROM email_send_log WHERE created_at_utc < ?"), any(Timestamp.class));
        verify(jdbcTemplate).update(eq("DELETE FROM audit_event WHERE created_at_utc < ?"), any(Timestamp.class));
    }

    @Test
    void defaultsKeepEmailAndAuditLogsFor90Days() {
        AppProperties defaults = new AppProperties();
        assertThat(defaults.getGdpr().getEmailLogRetentionDays()).isEqualTo(90);
        assertThat(defaults.getGdpr().getAuditLogRetentionDays()).isEqualTo(90);

        GdprRetentionService service = new GdprRetentionService(
                defaults, reservationRepository, jdbcTemplate, auditService);
        when(reservationRepository.anonymizePersonalDataBefore(any(Instant.class))).thenReturn(0);
        when(jdbcTemplate.update(anyString())).thenReturn(0);
        when(jdbcTemplate.update(anyString(), any(Timestamp.class))).thenReturn(0);

        service.enforceRetentionPolicies();

        ArgumentCaptor<Timestamp> emailCutoff = ArgumentCaptor.forClass(Timestamp.class);
        verify(jdbcTemplate).update(eq("DELETE FROM email_send_log WHERE created_at_utc < ?"), emailCutoff.capture());
        Instant cutoff = emailCutoff.getValue().toInstant();
        assertThat(cutoff).isBefore(Instant.now().minus(89, ChronoUnit.DAYS));
        assertThat(cutoff).isAfter(Instant.now().minus(91, ChronoUnit.DAYS));
    }

    @Test
    void enforceRetentionPolicies_deletesProcessedOutboxAsEmailLogsAfter30Days() {
        appProperties.getGdpr().setReservationPiiRetentionDays(365);
        appProperties.getGdpr().setEmailLogRetentionDays(90);
        when(reservationRepository.anonymizePersonalDataBefore(any(Instant.class))).thenReturn(0);
        when(jdbcTemplate.update(anyString())).thenReturn(0);
        when(jdbcTemplate.update(anyString(), any(Timestamp.class))).thenReturn(0);

        gdprRetentionService.enforceRetentionPolicies();

        ArgumentCaptor<Instant> reservationCutoff = ArgumentCaptor.forClass(Instant.class);
        verify(reservationRepository).anonymizePersonalDataBefore(reservationCutoff.capture());
        assertThat(ageDays(reservationCutoff.getValue())).isBetween(364L, 365L);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Timestamp> cutoff = ArgumentCaptor.forClass(Timestamp.class);
        verify(jdbcTemplate, times(3)).update(sql.capture(), cutoff.capture());

        Timestamp emailCutoff = null;
        Timestamp outboxCutoff = null;
        for (int i = 0; i < sql.getAllValues().size(); i++) {
            if (sql.getAllValues().get(i).startsWith("DELETE FROM email_send_log")) {
                emailCutoff = cutoff.getAllValues().get(i);
            }
            if (sql.getAllValues().get(i).startsWith("DELETE FROM outbox_event")) {
                outboxCutoff = cutoff.getAllValues().get(i);
            }
        }
        assertThat(emailCutoff).isNotNull();
        assertThat(ageDays(emailCutoff.toInstant())).isBetween(89L, 90L);
        assertThat(outboxCutoff).isNotNull();
        assertThat(ageDays(outboxCutoff.toInstant())).isBetween(29L, 30L);
        assertThat(outboxCutoff.toInstant()).isAfter(emailCutoff.toInstant());
        assertThat(outboxCutoff.toInstant()).isAfter(reservationCutoff.getValue());

        verify(jdbcTemplate).update(
                "DELETE FROM outbox_event WHERE processed_at IS NOT NULL AND processed_at < ?",
                outboxCutoff);

        ArgumentCaptor<String> anonymiseSql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate, times(2)).update(anonymiseSql.capture());
        String outboxAnonymise = anonymiseSql.getAllValues().stream()
                .filter(statement -> statement.contains("UPDATE outbox_event"))
                .findFirst()
                .orElseThrow();
        assertThat(outboxAnonymise).contains("processed_at IS NULL");
        assertThat(outboxAnonymise).contains("aggregate_type = 'RESERVATION'");
        assertThat(outboxAnonymise).contains("guest_email LIKE 'deleted+%@anonymized.invalid'");
        assertThat(outboxAnonymise).contains("guestEmail");
        assertThat(outboxAnonymise).contains("guestName");
        assertThat(outboxAnonymise).contains("cancelToken");
        assertThat(outboxAnonymise).doesNotContain("DELETE");
    }

    @Test
    void enforceRetentionPolicies_noopWhenDisabled() {
        appProperties.getGdpr().setRetentionEnabled(false);

        gdprRetentionService.enforceRetentionPolicies();

        verify(reservationRepository, never()).anonymizePersonalDataBefore(any(Instant.class));
        verify(jdbcTemplate, never()).update(anyString(), any(Timestamp.class));
    }

    private static long ageDays(Instant cutoff) {
        return Duration.between(cutoff, Instant.now()).toDays();
    }
}
