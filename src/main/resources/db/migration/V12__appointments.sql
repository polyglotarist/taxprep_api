-- btree_gist lets one exclusion constraint combine "same preparer" (=) with "overlapping time" (&&).
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE appointment (
    id             BIGSERIAL     PRIMARY KEY,
    client_id      BIGINT        NOT NULL REFERENCES client (id),
    preparer_id    BIGINT        NOT NULL REFERENCES app_user (id),
    engagement_id  BIGINT        REFERENCES engagement (id),
    starts_at      TIMESTAMPTZ   NOT NULL,
    ends_at        TIMESTAMPTZ   NOT NULL,
    topic          VARCHAR(200)  NOT NULL,
    status         VARCHAR(10)   NOT NULL CHECK (status IN ('BOOKED', 'CANCELED')),
    booked_by      VARCHAR(255)  NOT NULL,
    canceled_by    VARCHAR(255),
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CHECK (ends_at > starts_at),
    -- A preparer can never have two booked appointments that overlap, whatever the application does.
    CONSTRAINT no_double_booking EXCLUDE USING gist (
        preparer_id WITH =,
        tstzrange(starts_at, ends_at, '[)') WITH &&
    ) WHERE (status = 'BOOKED')
);

CREATE INDEX idx_appointment_client ON appointment (client_id, starts_at);
CREATE INDEX idx_appointment_preparer ON appointment (preparer_id, starts_at);
