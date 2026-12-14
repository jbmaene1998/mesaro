-- V63: When an outbox handler fails, the worker stores the soonest time it may try again.
-- NULL means due immediately, so existing unprocessed rows stay eligible. No backfill.

ALTER TABLE outbox_event
    ADD COLUMN IF NOT EXISTS next_attempt_at TIMESTAMPTZ;

COMMENT ON COLUMN outbox_event.next_attempt_at IS
    'Soonest time a worker may claim this row. NULL means due immediately.';

CREATE INDEX IF NOT EXISTS idx_outbox_event_due
    ON outbox_event (next_attempt_at, created_at)
    WHERE processed_at IS NULL;
