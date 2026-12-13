-- Owner signup records which terms and privacy texts were accepted, and when.
-- Nullable so accounts created before this migration stay valid.
-- Personal data: terms_accepted_version, terms_accepted_at.

ALTER TABLE user_account
    ADD COLUMN terms_accepted_version VARCHAR(64),
    ADD COLUMN terms_accepted_at TIMESTAMPTZ;

COMMENT ON COLUMN user_account.terms_accepted_version IS
    'Version of the terms and privacy policy the account holder accepted. Personal data.';
COMMENT ON COLUMN user_account.terms_accepted_at IS
    'UTC timestamp when the account holder accepted that version. Personal data.';
