-- Setup-guide facts and the in-app support email type.
-- Merge after #62 (V63), #111 (V64), and #113 (V65, V66).
-- V64 may already have created user_account.vat_number (VARCHAR(32)).
-- This file does not change that column when it exists.
-- booking_surface_seen_at is set when the public booking page or embed widget loads.

ALTER TABLE user_account
    ADD COLUMN IF NOT EXISTS vat_number VARCHAR(32);

ALTER TABLE user_account
    ADD COLUMN IF NOT EXISTS vat_verified_at TIMESTAMP;

COMMENT ON COLUMN user_account.vat_verified_at IS
    'When the stored VAT number passed the local format check on this branch. Not a VIES confirmation.';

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
