CREATE TABLE test_payment_method (
    id UUID PRIMARY KEY,
    account_code VARCHAR(64) NOT NULL,
    method_type VARCHAR(64) NOT NULL,
    country VARCHAR(2),
    currency VARCHAR(3),
    instrument_data JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_test_payment_method UNIQUE NULLS NOT DISTINCT (account_code, method_type, country, currency)
);


COMMENT ON COLUMN test_payment_method.id IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_payment_method.account_code IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_payment_method.method_type IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_payment_method.country IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_payment_method.currency IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_payment_method.instrument_data IS '{"pii_category": "Financial Data"}';
COMMENT ON COLUMN test_payment_method.created_at IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_payment_method.updated_at IS '{"pii_category": "Not apply"}';
