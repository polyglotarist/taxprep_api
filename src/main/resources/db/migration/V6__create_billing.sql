CREATE SEQUENCE invoice_number_seq START 1;

CREATE TABLE invoice (
    id              BIGSERIAL     PRIMARY KEY,
    invoice_number  VARCHAR(20)   NOT NULL UNIQUE,
    engagement_id   BIGINT        NOT NULL REFERENCES engagement (id),
    status          VARCHAR(10)   NOT NULL,
    issued_on       DATE,
    due_on          DATE,
    notes           VARCHAR(500),
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version         BIGINT        NOT NULL DEFAULT 0
);

-- One live invoice per engagement; a voided one can be replaced.
CREATE UNIQUE INDEX uq_invoice_engagement ON invoice (engagement_id) WHERE status <> 'VOID';
CREATE INDEX idx_invoice_status ON invoice (status);

CREATE TABLE invoice_line (
    id           BIGSERIAL     PRIMARY KEY,
    invoice_id   BIGINT        NOT NULL REFERENCES invoice (id) ON DELETE CASCADE,
    line_type    VARCHAR(20)   NOT NULL,
    description  VARCHAR(200)  NOT NULL,
    quantity     INT           NOT NULL CHECK (quantity > 0),
    unit_price   NUMERIC(10,2) NOT NULL CHECK (unit_price >= 0)
);

CREATE INDEX idx_invoice_line_invoice ON invoice_line (invoice_id);

CREATE TABLE payment (
    id           BIGSERIAL     PRIMARY KEY,
    invoice_id   BIGINT        NOT NULL REFERENCES invoice (id),
    amount       NUMERIC(10,2) NOT NULL CHECK (amount > 0),
    method       VARCHAR(10)   NOT NULL,
    reference    VARCHAR(30),
    received_on  DATE          NOT NULL,
    recorded_by  VARCHAR(255)  NOT NULL,
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_payment_invoice ON payment (invoice_id);
