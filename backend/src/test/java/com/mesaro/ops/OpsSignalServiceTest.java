package com.mesaro.ops;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OpsSignalServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Test
    void stuckOutboxCountIgnoresRowsWaitingOnBackoff() {
        when(jdbcTemplate.queryForObject(contains("stripe_webhook_event"), eq(Long.class))).thenReturn(0L);
        when(jdbcTemplate.queryForObject(contains("outbox_event"), eq(Long.class), any(Timestamp.class))).thenReturn(2L);
        OpsSignalService service = new OpsSignalService(jdbcTemplate, false, 15);

        OpsSignalService.Snapshot snapshot = service.snapshot();

        assertThat(snapshot.stuckOutbox()).isEqualTo(2);
        assertThat(snapshot.healthy()).isFalse();
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).queryForObject(sql.capture(), eq(Long.class), any(Timestamp.class));
        assertThat(sql.getValue()).contains("processed_at IS NULL");
        assertThat(sql.getValue()).contains("next_attempt_at IS NULL OR next_attempt_at <= now()");
    }
}
