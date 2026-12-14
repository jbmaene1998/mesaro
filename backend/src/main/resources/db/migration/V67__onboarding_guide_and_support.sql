-- Setup-guide widget fact and the in-app support email type.
-- Merge after #62 (V63), #111 (V64), and #113 (V65, V66).
-- VAT number and vat_validation_status belong to #111. This file does not touch them.
-- booking_surface_seen_at is set when the public booking page or embed widget loads.

ALTER TABLE restaurant
    ADD COLUMN IF NOT EXISTS booking_surface_seen_at TIMESTAMP;

COMMENT ON COLUMN restaurant.booking_surface_seen_at IS
    'First public load of the booking page or embed widget. Dashboard copy actions do not set this.';

ALTER TABLE email_send_log
    DROP CONSTRAINT IF EXISTS email_send_log_type_valid;

ALTER TABLE email_send_log
    ADD CONSTRAINT email_send_log_type_valid CHECK (
        email_type IN (
            'RESERVATION_CONFIRMATION',
            'RESERVATION_CANCELLED',
            'RESERVATION_REMINDER',
            'STAFF_INVITE',
            'STAFF_REMOVAL',
            'PASSWORD_RESET',
            'ACCOUNT_WELCOME',
            'BILLING_TRIAL_ENDING',
            'BILLING_PAYMENT_FAILED',
            'BILLING_SUBSCRIPTION_ENDED',
            'SUPPORT_REQUEST'
        )
        OR email_type LIKE 'BILLING_TRIAL_ENDING:%'
    );
