CREATE TABLE engagement (
    id               BIGSERIAL     PRIMARY KEY,
    client_id        BIGINT        NOT NULL REFERENCES client (id),
    tax_service_id   BIGINT        NOT NULL REFERENCES tax_service (id),
    tax_year         SMALLINT      NOT NULL CHECK (tax_year BETWEEN 2000 AND 2100),
    preparer_id      BIGINT        REFERENCES app_user (id),
    status           VARCHAR(20)   NOT NULL,
    extension_filed  BOOLEAN       NOT NULL DEFAULT FALSE,
    due_date         DATE,
    quoted_fee       NUMERIC(10,2) NOT NULL CHECK (quoted_fee >= 0),
    notes            VARCHAR(1000),
    signed_at        TIMESTAMPTZ,
    filed_at         TIMESTAMPTZ,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version          BIGINT        NOT NULL DEFAULT 0
);

-- One live engagement per client, service and tax year. Canceled ones don't count.
CREATE UNIQUE INDEX uq_engagement_client_service_year
    ON engagement (client_id, tax_service_id, tax_year)
    WHERE status <> 'CANCELED';

CREATE INDEX idx_engagement_status ON engagement (status);
CREATE INDEX idx_engagement_preparer ON engagement (preparer_id);
CREATE INDEX idx_engagement_due_date ON engagement (due_date);

CREATE TABLE engagement_status_change (
    id             BIGSERIAL     PRIMARY KEY,
    engagement_id  BIGINT        NOT NULL REFERENCES engagement (id),
    from_status    VARCHAR(20),
    to_status      VARCHAR(20)   NOT NULL,
    changed_by     VARCHAR(255)  NOT NULL,
    note           VARCHAR(500),
    changed_at     TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_status_change_engagement ON engagement_status_change (engagement_id, changed_at);
