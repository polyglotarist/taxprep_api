-- Uploaded files' bytes, for hosts without a lasting disk (app.storage.type=database, used by the public demo).
-- With the default app.storage.type=local the files stay on disk and this table stays empty.
CREATE TABLE stored_file (
    storage_key  VARCHAR(36)  PRIMARY KEY,
    content      BYTEA        NOT NULL,
    size_bytes   BIGINT       NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
