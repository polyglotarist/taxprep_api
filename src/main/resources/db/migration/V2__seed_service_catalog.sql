INSERT INTO service_category (code, name, description) VALUES
    ('IND', 'Individual',  'Personal income tax returns and related filings'),
    ('BUS', 'Business',    'Returns for corporations, partnerships and sole proprietors'),
    ('ADV', 'Advisory',    'Planning, audit support and bookkeeping');

INSERT INTO tax_service (code, name, base_fee, estimated_hours, description, service_category_id) VALUES
    ('1040',     'Individual Return (Form 1040)',      275.00,  2.0, 'Federal individual return with standard or itemized deductions', (SELECT id FROM service_category WHERE code = 'IND')),
    ('1040-SC',  'Self-Employed (1040 + Schedule C)',  450.00,  3.5, 'Individual return with sole-proprietor business income',          (SELECT id FROM service_category WHERE code = 'IND')),
    ('STATE',    'State Return',                       125.00,  1.0, 'One state income tax return',                                       (SELECT id FROM service_category WHERE code = 'IND')),
    ('1040-X',   'Amended Return (Form 1040-X)',       225.00,  2.0, 'Correct a previously filed individual return',                      (SELECT id FROM service_category WHERE code = 'IND')),
    ('4868',     'Extension (Form 4868)',               75.00,  0.5, 'Automatic six-month extension to file to October 15',              (SELECT id FROM service_category WHERE code = 'IND')),
    ('1120',     'C Corporation Return (Form 1120)',  1200.00, 10.0, 'Federal corporate income tax return',                               (SELECT id FROM service_category WHERE code = 'BUS')),
    ('1120-S',   'S Corporation Return (Form 1120-S)', 950.00,  8.0, 'S corporation return with Schedule K-1s',                           (SELECT id FROM service_category WHERE code = 'BUS')),
    ('1065',     'Partnership Return (Form 1065)',     900.00,  8.0, 'Partnership or multi-member LLC return with Schedule K-1s',         (SELECT id FROM service_category WHERE code = 'BUS')),
    ('PLAN',     'Tax Planning Session',               200.00,  1.5, 'Year-round planning to reduce next year''s tax',                    (SELECT id FROM service_category WHERE code = 'ADV')),
    ('AUDIT',    'Audit Support',                      350.00,  4.0, 'Respond to IRS or state notices and represent the client',          (SELECT id FROM service_category WHERE code = 'ADV')),
    ('BOOK',     'Monthly Bookkeeping',                300.00,  4.0, 'Monthly reconciliation and financial statements',                   (SELECT id FROM service_category WHERE code = 'ADV'));
