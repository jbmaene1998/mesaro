-- V62: Keep platform access until the paid Stripe period ends after cancellation.
-- Terms promise access through the end of the current billing period.
-- Founder approval required before this migration is applied to a shared database.

ALTER TABLE user_account
    ADD COLUMN IF NOT EXISTS billing_access_until TIMESTAMPTZ;

COMMENT ON COLUMN user_account.billing_access_until IS
    'When set on a CANCELED owner, guest booking and other billing-guarded writes stay open until this instant (end of the paid Stripe period).';

CREATE INDEX IF NOT EXISTS user_account_canceled_access_until_idx
    ON user_account (billing_access_until)
    WHERE billing_status = 'CANCELED' AND billing_access_until IS NOT NULL;
