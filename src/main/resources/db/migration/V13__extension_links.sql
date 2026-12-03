-- An extension engagement (Form 4868 or 7004) points at the return it extends.
ALTER TABLE engagement ADD COLUMN extends_engagement_id BIGINT REFERENCES engagement (id);

-- One live extension per return; canceled ones don't count.
CREATE UNIQUE INDEX uq_engagement_one_live_extension
    ON engagement (extends_engagement_id)
    WHERE extends_engagement_id IS NOT NULL AND status <> 'CANCELED';

-- Business extensions: Form 7004 covers 1120, 1120-S and 1065.
INSERT INTO tax_service (code, name, base_fee, estimated_hours, description, service_category_id)
SELECT '7004', 'Business Extension (Form 7004)', 150.00, 1.0,
       'Automatic six-month extension for corporation and partnership returns',
       id FROM service_category WHERE code = 'BUS';

INSERT INTO required_document (tax_service_id, document_type, description, required)
SELECT id, 'PROFIT_LOSS', 'Year-to-date profit and loss to estimate the tax', TRUE FROM tax_service WHERE code = '7004';
