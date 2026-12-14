-- V64: Owner VAT profile, VIES check evidence, and gapless invoice / credit-note series.
--
-- Additive only. Highest migration on dev is V62 (owner billing_access_until, PR #61).
-- V63 is already used by open PR #62 (outbox next_attempt_at). This file is V64 so the
-- two branches can merge without a Flyway version clash.
--
-- Existing owners receive vat_validation_status 'NONE' from the column default.
-- No VAT numbers are backfilled.

ALTER TABLE user_account
    ADD COLUMN billing_country VARCHAR(2),
    ADD COLUMN billing_legal_name VARCHAR(200),
    ADD COLUMN billing_address_line VARCHAR(200),
    ADD COLUMN billing_city VARCHAR(120),
    ADD COLUMN billing_postal_code VARCHAR(20),
    ADD COLUMN vat_number VARCHAR(32),
    ADD COLUMN vat_validation_status VARCHAR(20) NOT NULL DEFAULT 'NONE';

ALTER TABLE user_account
    ADD CONSTRAINT user_account_vat_validation_status_chk
        CHECK (vat_validation_status IN ('NONE', 'PENDING', 'VALID', 'INVALID', 'UNAVAILABLE'));

COMMENT ON COLUMN user_account.vat_number IS
    'Customer VAT number supplied for invoicing. Not a secret, but it is personal/business data.';
COMMENT ON COLUMN user_account.vat_validation_status IS
    'NONE = not checked. PENDING = VIES unavailable, Spanish VAT applies until a later check. VALID / INVALID are VIES results. UNAVAILABLE is reserved and not written by the app (evidence stores UNAVAILABLE; the profile stays PENDING).';

CREATE TABLE vat_check_evidence (
    id                       BIGSERIAL PRIMARY KEY,
    user_id                  BIGINT NOT NULL REFERENCES user_account (id),
    vat_number               VARCHAR(32) NOT NULL,
    country_code             VARCHAR(2) NOT NULL,
    result                   VARCHAR(20) NOT NULL,
    checked_at               TIMESTAMPTZ NOT NULL,
    CONSTRAINT vat_check_evidence_result_chk
        CHECK (result IN ('VALID', 'INVALID', 'UNAVAILABLE'))
);

CREATE INDEX vat_check_evidence_user_checked_idx
    ON vat_check_evidence (user_id, checked_at DESC);

COMMENT ON TABLE vat_check_evidence IS
    'VAT number, country, validation result and timestamp only. Nothing else from a VIES response is stored.';

-- One counter row per series. The next number is taken with SELECT ... FOR UPDATE
-- in the same transaction as the billing_document insert, so concurrent issuers
-- block on the row and a rollback does not leave a gap.
CREATE TABLE billing_number_sequence (
    series     VARCHAR(20) PRIMARY KEY,
    next_value BIGINT NOT NULL,
    CONSTRAINT billing_number_sequence_positive_chk CHECK (next_value >= 1)
);

INSERT INTO billing_number_sequence (series, next_value) VALUES
    ('INVOICE', 1),
    ('CREDIT_NOTE', 1);

CREATE TABLE billing_document (
    id                     BIGSERIAL PRIMARY KEY,
    series                 VARCHAR(20) NOT NULL,
    sequence_number        BIGINT NOT NULL,
    document_number        VARCHAR(40) NOT NULL,
    user_id                BIGINT NOT NULL REFERENCES user_account (id),
    stripe_invoice_id      VARCHAR(100),
    stripe_credit_note_id  VARCHAR(120),
    corrects_document_id   BIGINT REFERENCES billing_document (id),
    issued_at              TIMESTAMPTZ NOT NULL,
    customer_legal_name    VARCHAR(200) NOT NULL,
    customer_country       VARCHAR(2) NOT NULL,
    customer_address       VARCHAR(400) NOT NULL,
    customer_vat_number    VARCHAR(32),
    seller_legal_name      VARCHAR(200) NOT NULL,
    seller_nif             VARCHAR(32) NOT NULL,
    seller_address         VARCHAR(400) NOT NULL,
    description            VARCHAR(400) NOT NULL,
    currency               VARCHAR(3) NOT NULL DEFAULT 'EUR',
    net_cents              INTEGER NOT NULL,
    vat_cents              INTEGER NOT NULL,
    gross_cents            INTEGER NOT NULL,
    vat_rate_bps           INTEGER NOT NULL,
    tax_treatment          VARCHAR(30) NOT NULL,
    reverse_charge_mention VARCHAR(300),
    status                 VARCHAR(20) NOT NULL,
    paid                   BOOLEAN NOT NULL DEFAULT FALSE,
    quantity               INTEGER NOT NULL,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT billing_document_series_chk CHECK (series IN ('INVOICE', 'CREDIT_NOTE')),
    CONSTRAINT billing_document_status_chk CHECK (status IN ('ISSUED', 'VOIDED')),
    CONSTRAINT billing_document_treatment_chk
        CHECK (tax_treatment IN ('SPANISH_IVA', 'REVERSE_CHARGE', 'OUT_OF_SCOPE')),
    CONSTRAINT billing_document_amounts_chk
        CHECK (net_cents >= 0 AND vat_cents >= 0 AND gross_cents = net_cents + vat_cents),
    CONSTRAINT billing_document_quantity_chk CHECK (quantity >= 1),
    CONSTRAINT billing_document_credit_target_chk CHECK (
        (series = 'INVOICE' AND corrects_document_id IS NULL)
        OR (series = 'CREDIT_NOTE' AND corrects_document_id IS NOT NULL)
    ),
    CONSTRAINT billing_document_series_seq_uk UNIQUE (series, sequence_number),
    CONSTRAINT billing_document_number_uk UNIQUE (document_number)
);

CREATE UNIQUE INDEX billing_document_stripe_invoice_uk
    ON billing_document (stripe_invoice_id)
    WHERE series = 'INVOICE' AND stripe_invoice_id IS NOT NULL;

CREATE UNIQUE INDEX billing_document_stripe_credit_note_uk
    ON billing_document (stripe_credit_note_id)
    WHERE stripe_credit_note_id IS NOT NULL;

CREATE INDEX billing_document_user_idx ON billing_document (user_id, series, issued_at);

COMMENT ON TABLE billing_document IS
    'Agasari invoice (F-) and credit-note (R-) series. Numbers are allocated only for issued or voided documents. Deleted drafts are not inserted, so they do not consume a number. Voided invoices keep the number.';
