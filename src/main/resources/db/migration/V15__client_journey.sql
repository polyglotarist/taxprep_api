-- A client asks for a price, the firm answers with an estimate, the client accepts it and the engagement opens.
CREATE TABLE estimate_request (
    id              BIGSERIAL     PRIMARY KEY,
    client_id       BIGINT        NOT NULL REFERENCES client (id),
    tax_service_id  BIGINT        NOT NULL REFERENCES tax_service (id),
    tax_year        SMALLINT      NOT NULL CHECK (tax_year BETWEEN 2000 AND 2100),
    details         VARCHAR(800),
    status          VARCHAR(10)   NOT NULL CHECK (status IN ('NEW', 'QUOTED', 'ACCEPTED', 'DECLINED', 'CLOSED')),
    quoted_fee      NUMERIC(10,2) CHECK (quoted_fee > 0),
    reply           VARCHAR(800),
    preparer_id     BIGINT        REFERENCES app_user (id),
    quoted_by       VARCHAR(255),
    quoted_at       TIMESTAMPTZ,
    valid_until     DATE,
    decided_at      TIMESTAMPTZ,
    engagement_id   BIGINT        UNIQUE REFERENCES engagement (id),
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version         BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT ck_quoted_has_fee CHECK (status <> 'QUOTED' OR (quoted_fee IS NOT NULL AND valid_until IS NOT NULL)),
    CONSTRAINT ck_accepted_has_engagement CHECK (status <> 'ACCEPTED' OR engagement_id IS NOT NULL)
);

-- One open request per client, service and tax year
CREATE UNIQUE INDEX uq_estimate_request_open
    ON estimate_request (client_id, tax_service_id, tax_year)
    WHERE status IN ('NEW', 'QUOTED');
CREATE INDEX idx_estimate_request_status ON estimate_request (status, created_at);

-- What the finished return says, and the client's approval of it (Form 8879 in real life) before it is filed.
-- result_amount: positive = refund, negative = tax owed, 0 = nothing either way.
ALTER TABLE engagement ADD COLUMN result_amount    NUMERIC(12,2);
ALTER TABLE engagement ADD COLUMN return_signed_at TIMESTAMPTZ;
ALTER TABLE engagement ADD COLUMN return_signed_by VARCHAR(255);
