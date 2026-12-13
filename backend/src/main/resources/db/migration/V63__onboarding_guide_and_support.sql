-- Setup-guide facts and the in-app support email type.
-- VAT is format-checked in the API. booking_surface_seen_at is set when the
-- public booking page or embed widget is actually loaded.

ALTER TABLE user_account
    ADD COLUMN IF NOT EXISTS vat_number VARCHAR(20),
    ADD COLUMN IF NOT EXISTS vat_verified_at TIMESTAMP;

COMMENT ON COLUMN user_account.vat_number IS
    'EU VAT number supplied by the owner. Format-checked locally. Not a VIES confirmation.';
COMMENT ON COLUMN user_account.vat_verified_at IS
    'When the stored VAT number passed the local format check.';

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
