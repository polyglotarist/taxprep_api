-- What each service needs from the client. Copied onto every new engagement as its checklist.
CREATE TABLE required_document (
    id              BIGSERIAL     PRIMARY KEY,
    tax_service_id  BIGINT        NOT NULL REFERENCES tax_service (id),
    document_type   VARCHAR(30)   NOT NULL,
    description     VARCHAR(200)  NOT NULL,
    required        BOOLEAN       NOT NULL DEFAULT TRUE,
    UNIQUE (tax_service_id, document_type)
);

CREATE TABLE engagement_document (
    id                BIGSERIAL     PRIMARY KEY,
    engagement_id     BIGINT        NOT NULL REFERENCES engagement (id),
    document_type     VARCHAR(30)   NOT NULL,
    description       VARCHAR(200)  NOT NULL,
    required          BOOLEAN       NOT NULL,
    status            VARCHAR(20)   NOT NULL,
    rejection_reason  VARCHAR(500),
    file_name         VARCHAR(255),
    content_type      VARCHAR(100),
    size_bytes        BIGINT,
    storage_key       VARCHAR(100)  UNIQUE,
    uploaded_by       VARCHAR(255),
    uploaded_at       TIMESTAMPTZ,
    reviewed_by       VARCHAR(255),
    reviewed_at       TIMESTAMPTZ,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version           BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT ck_rejected_needs_reason CHECK (status <> 'REJECTED' OR rejection_reason IS NOT NULL)
);

CREATE INDEX idx_engagement_document_engagement ON engagement_document (engagement_id);

INSERT INTO required_document (tax_service_id, document_type, description, required)
SELECT s.id, d.document_type, d.description, d.required
FROM tax_service s
JOIN (VALUES
    ('1040',    'PHOTO_ID',          'Driver''s license or passport (front and back)',       TRUE),
    ('1040',    'PRIOR_YEAR_RETURN', 'Last year''s federal return',                          TRUE),
    ('1040',    'W2',                'W-2 from every employer',                              TRUE),
    ('1040',    'FORM_1099_INT',     '1099-INT / 1099-DIV for interest and dividends',       FALSE),
    ('1040',    'FORM_1098',         '1098 mortgage interest statement',                     FALSE),
    ('1040-SC', 'PHOTO_ID',          'Driver''s license or passport (front and back)',       TRUE),
    ('1040-SC', 'PRIOR_YEAR_RETURN', 'Last year''s federal return',                          TRUE),
    ('1040-SC', 'FORM_1099_NEC',     '1099-NEC / 1099-K for business income',                TRUE),
    ('1040-SC', 'PROFIT_LOSS',       'Business income and expense summary for the year',     TRUE),
    ('1040-SC', 'W2',                'W-2 if you also had a job',                            FALSE),
    ('STATE',   'PRIOR_YEAR_RETURN', 'Last year''s state return',                            TRUE),
    ('1040-X',  'PRIOR_YEAR_RETURN', 'The original return being amended',                    TRUE),
    ('1040-X',  'OTHER',             'Corrected or missing forms (W-2c, late 1099s)',        TRUE),
    ('4868',    'OTHER',             'Estimate of income and payments made so far',          TRUE),
    ('1120',    'PROFIT_LOSS',       'Profit and loss statement for the year',               TRUE),
    ('1120',    'BALANCE_SHEET',     'Year-end balance sheet',                               TRUE),
    ('1120',    'PRIOR_YEAR_RETURN', 'Last year''s Form 1120',                               TRUE),
    ('1120',    'BANK_STATEMENT',    'December bank and credit card statements',             FALSE),
    ('1120-S',  'PROFIT_LOSS',       'Profit and loss statement for the year',               TRUE),
    ('1120-S',  'BALANCE_SHEET',     'Year-end balance sheet',                               TRUE),
    ('1120-S',  'PRIOR_YEAR_RETURN', 'Last year''s Form 1120-S with K-1s',                   TRUE),
    ('1065',    'PROFIT_LOSS',       'Profit and loss statement for the year',               TRUE),
    ('1065',    'BALANCE_SHEET',     'Year-end balance sheet',                               TRUE),
    ('1065',    'PRIOR_YEAR_RETURN', 'Last year''s Form 1065 with K-1s',                     TRUE),
    ('PLAN',    'PRIOR_YEAR_RETURN', 'Most recent federal return',                           TRUE),
    ('AUDIT',   'IRS_NOTICE',        'Every page of the IRS or state notice',                TRUE),
    ('AUDIT',   'PRIOR_YEAR_RETURN', 'The return the notice is about',                       TRUE),
    ('BOOK',    'BANK_STATEMENT',    'Bank and credit card statements for the month',        TRUE)
) AS d (service_code, document_type, description, required) ON d.service_code = s.code;
