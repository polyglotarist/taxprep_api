CREATE TABLE client (
    id              BIGSERIAL     PRIMARY KEY,
    client_type     VARCHAR(20)   NOT NULL,
    first_name      VARCHAR(100)  NOT NULL,
    last_name       VARCHAR(100)  NOT NULL,
    business_name   VARCHAR(200),
    email           VARCHAR(255)  NOT NULL UNIQUE,
    phone           VARCHAR(30),
    street          VARCHAR(200),
    city            VARCHAR(100),
    state           VARCHAR(2),
    zip             VARCHAR(10),
    filing_status   VARCHAR(30),
    tax_id_last4    VARCHAR(4),
    notes           VARCHAR(1000),
    anonymised      BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version         BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT ck_client_business_name CHECK (client_type <> 'BUSINESS' OR business_name IS NOT NULL OR anonymised),
    CONSTRAINT ck_client_tax_id_last4 CHECK (tax_id_last4 ~ '^[0-9]{4}$')
);

CREATE INDEX idx_client_last_name ON client (lower(last_name));
CREATE INDEX idx_client_business_name ON client (lower(business_name));
