-- One conversation per engagement between the client (portal) and the firm.
CREATE TABLE message (
    id             BIGSERIAL      PRIMARY KEY,
    engagement_id  BIGINT         NOT NULL REFERENCES engagement (id),
    from_client    BOOLEAN        NOT NULL,
    sender_email   VARCHAR(255)   NOT NULL,
    sender_name    VARCHAR(200)   NOT NULL,
    body           VARCHAR(4000)  NOT NULL CHECK (length(trim(body)) > 0),
    sent_at        TIMESTAMPTZ    NOT NULL,
    read_at        TIMESTAMPTZ    -- when the other side first opened the thread after this message
);

CREATE INDEX idx_message_engagement ON message (engagement_id, sent_at);
CREATE INDEX idx_message_unread ON message (from_client, engagement_id) WHERE read_at IS NULL;
