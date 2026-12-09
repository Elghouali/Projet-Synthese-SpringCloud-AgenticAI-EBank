CREATE TABLE bank_accounts (
  id VARCHAR(255) PRIMARY KEY,
  customer_id BIGINT NOT NULL,
  type VARCHAR(255) NOT NULL CHECK (type IN ('CURRENT','SAVINGS')),
  balance NUMERIC(19,2) NOT NULL CHECK (balance >= 0),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  version BIGINT
);
CREATE INDEX idx_account_customer ON bank_accounts (customer_id);
CREATE TABLE account_operations (
  id VARCHAR(255) PRIMARY KEY,
  operation_type VARCHAR(255) NOT NULL,
  source_id VARCHAR(255) NOT NULL,
  destination_id VARCHAR(255),
  amount NUMERIC(19,2) NOT NULL CHECK (amount >= 0),
  occurred_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_op_source ON account_operations (source_id);
CREATE INDEX idx_op_destination ON account_operations (destination_id);
