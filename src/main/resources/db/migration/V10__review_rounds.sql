-- Each time a preparer submits a return for review, a round opens; a reviewer closes it by approving or returning it.
CREATE TABLE review_round (
    id             BIGSERIAL     PRIMARY KEY,
    engagement_id  BIGINT        NOT NULL REFERENCES engagement (id),
    round          INT           NOT NULL CHECK (round > 0),
    submitted_by   VARCHAR(255)  NOT NULL,
    submitted_at   TIMESTAMPTZ   NOT NULL,
    decision       VARCHAR(10)   CHECK (decision IN ('APPROVED', 'RETURNED')),
    reviewed_by    VARCHAR(255),
    comments       VARCHAR(2000),
    decided_at     TIMESTAMPTZ,
    UNIQUE (engagement_id, round),
    CONSTRAINT ck_returned_needs_comments CHECK (decision <> 'RETURNED' OR comments IS NOT NULL)
);

-- At most one open round per engagement
CREATE UNIQUE INDEX uq_review_round_open ON review_round (engagement_id) WHERE decision IS NULL;
