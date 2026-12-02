CREATE TABLE service_category (
    id           BIGSERIAL     PRIMARY KEY,
    code         VARCHAR(20)   NOT NULL UNIQUE,
    name         VARCHAR(100)  NOT NULL,
    description  VARCHAR(500),
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version      BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE tax_service (
    id                   BIGSERIAL     PRIMARY KEY,
    code                 VARCHAR(20)   NOT NULL UNIQUE,
    name                 VARCHAR(100)  NOT NULL,
    base_fee             NUMERIC(10,2) NOT NULL CHECK (base_fee >= 0),
    estimated_hours      NUMERIC(5,1)  NOT NULL CHECK (estimated_hours > 0),
    description          VARCHAR(500),
    active               BOOLEAN       NOT NULL DEFAULT TRUE,
    service_category_id  BIGINT        NOT NULL REFERENCES service_category (id),
    created_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version              BIGINT        NOT NULL DEFAULT 0
);

CREATE INDEX idx_tax_service_category ON tax_service (service_category_id);
CREATE INDEX idx_tax_service_active ON tax_service (active);
