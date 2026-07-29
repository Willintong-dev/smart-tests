CREATE TABLE test_run (
    id UUID PRIMARY KEY,
    account_code VARCHAR(64) NOT NULL,
    global_provider VARCHAR(64),
    status VARCHAR(16) NOT NULL,
    requested_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ
);

CREATE INDEX idx_test_run_account_requested ON test_run (account_code, requested_at DESC);

COMMENT ON COLUMN test_run.id IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_run.account_code IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_run.global_provider IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_run.status IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_run.requested_at IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_run.completed_at IS '{"pii_category": "Not apply"}';

CREATE TABLE test_combination (
    id UUID PRIMARY KEY,
    test_run_id UUID NOT NULL REFERENCES test_run (id) ON DELETE CASCADE,
    position INT NOT NULL,
    method_type VARCHAR(64) NOT NULL,
    country VARCHAR(2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    provider VARCHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL,
    failure_stage VARCHAR(16),
    failure_reason TEXT,
    match_quality VARCHAR(32),
    prod_payment_id VARCHAR(128),
    prod_trace_id VARCHAR(128),
    prod_request JSONB,
    prod_gateway_response JSONB,
    staging_trace_id VARCHAR(128),
    staging_request JSONB,
    staging_gateway_response JSONB,
    staging_public_api_response JSONB,
    comparison JSONB,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_test_combination_run ON test_combination (test_run_id);

COMMENT ON COLUMN test_combination.id IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.test_run_id IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.position IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.method_type IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.country IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.currency IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.provider IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.status IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.failure_stage IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.failure_reason IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.match_quality IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.prod_payment_id IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.prod_trace_id IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.prod_request IS '{"pii_category": "Financial Data"}';
COMMENT ON COLUMN test_combination.prod_gateway_response IS '{"pii_category": "Financial Data"}';
COMMENT ON COLUMN test_combination.staging_trace_id IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.staging_request IS '{"pii_category": "Financial Data"}';
COMMENT ON COLUMN test_combination.staging_gateway_response IS '{"pii_category": "Financial Data"}';
COMMENT ON COLUMN test_combination.staging_public_api_response IS '{"pii_category": "Financial Data"}';
COMMENT ON COLUMN test_combination.comparison IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.created_at IS '{"pii_category": "Not apply"}';
COMMENT ON COLUMN test_combination.updated_at IS '{"pii_category": "Not apply"}';
