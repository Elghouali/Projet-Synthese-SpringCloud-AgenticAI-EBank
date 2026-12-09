CREATE TABLE bank_idempotency (
 id VARCHAR(64) PRIMARY KEY,
 request_hash VARCHAR(64) NOT NULL,
 response_json VARCHAR(4096),
 created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
